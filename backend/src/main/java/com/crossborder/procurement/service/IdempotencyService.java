package com.crossborder.procurement.service;

import com.crossborder.procurement.common.ApiException;
import com.crossborder.procurement.domain.IdempotencyRecord;
import com.crossborder.procurement.repo.IdempotencyRecordRepository;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.security.CurrentUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.function.Supplier;

/**
 * Persisted idempotency keys make client retries return the original result.
 * Unique (user, scope, key) plus the business unique constraints prevent
 * duplicate confirmations even when two requests race.
 */
@Service
@RequiredArgsConstructor
public class IdempotencyService {

    private final IdempotencyRecordRepository repository;
    private final ObjectMapper objectMapper;
    private final CurrentUser currentUser;

    public <T> T execute(String scope, String key, Object request, Class<T> responseType, Supplier<T> action) {
        AuthUser user = currentUser.require();
        if (key == null || key.isBlank()) {
            return action.get();
        }
        String idemKey = key.trim();
        String requestHash = hash(request);
        var existing = repository.findByUserIdAndScopeAndIdemKey(user.id(), scope, idemKey);
        if (existing.isPresent()) {
            return replay(existing.get(), requestHash, responseType);
        }
        IdempotencyRecord record = new IdempotencyRecord();
        record.setUserId(user.id());
        record.setScope(scope);
        record.setIdemKey(idemKey);
        record.setRequestHash(requestHash);
        try {
            repository.saveAndFlush(record);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict("IDEMPOTENCY_IN_PROGRESS",
                    "相同请求正在处理中，请稍后重试");
        }
        T result = action.get();
        try {
            record.setResponseJson(objectMapper.writeValueAsString(result));
        } catch (Exception ex) {
            throw ApiException.conflict("IDEMPOTENCY_SERIALIZATION_FAILED", "无法记录幂等结果");
        }
        repository.save(record);
        return result;
    }

    private <T> T replay(IdempotencyRecord record, String requestHash, Class<T> responseType) {
        if (record.getRequestHash() != null && requestHash != null
                && !record.getRequestHash().equals(requestHash)) {
            throw ApiException.conflict("IDEMPOTENCY_KEY_REUSED",
                    "同一幂等键被用于不同的请求内容，请使用新的幂等键");
        }
        if (record.getResponseJson() == null) {
            throw ApiException.conflict("IDEMPOTENCY_IN_PROGRESS", "相同请求正在处理中，请稍后重试");
        }
        try {
            return objectMapper.readValue(record.getResponseJson(), responseType);
        } catch (Exception ex) {
            throw ApiException.conflict("IDEMPOTENCY_REPLAY_FAILED", "无法还原幂等结果，请刷新查看最新状态");
        }
    }

    private String hash(Object request) {
        if (request == null) {
            return null;
        }
        try {
            byte[] json = objectMapper.writeValueAsString(request).getBytes(StandardCharsets.UTF_8);
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(json);
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            return null;
        }
    }
}

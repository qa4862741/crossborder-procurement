package com.crossborder.procurement.service;

import com.crossborder.procurement.domain.AuditLog;
import com.crossborder.procurement.repo.AuditLogRepository;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.security.CurrentUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository repository;
    private final ObjectMapper objectMapper;
    private final CurrentUser currentUser;

    public void log(String action, String objectType, Long objectId, Object before, Object after) {
        log(action, objectType, objectId, before, after, null);
    }

    public void log(String action, String objectType, Long objectId, Object before, Object after, String extra) {
        try {
            AuditLog entry = new AuditLog();
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.getPrincipal() instanceof AuthUser user) {
                entry.setActorId(user.id());
                entry.setActorName(user.displayName());
            }
            entry.setAction(action);
            entry.setObjectType(objectType);
            entry.setObjectId(objectId);
            entry.setBeforeJson(toJson(before));
            entry.setAfterJson(toJson(after));
            entry.setExtra(extra);
            entry.setIp(clientIp());
            repository.save(entry);
        } catch (Exception ex) {
            log.error("Failed to write audit log action={} object={}#{}", action, objectType, objectId, ex);
        }
    }

    public void logAs(Long actorId, String actorName, String action, String objectType, Long objectId,
                      Object before, Object after) {
        try {
            AuditLog entry = new AuditLog();
            entry.setActorId(actorId);
            entry.setActorName(actorName);
            entry.setAction(action);
            entry.setObjectType(objectType);
            entry.setObjectId(objectId);
            entry.setBeforeJson(toJson(before));
            entry.setAfterJson(toJson(after));
            entry.setIp(clientIp());
            repository.save(entry);
        } catch (Exception ex) {
            log.error("Failed to write audit log action={} object={}#{}", action, objectType, objectId, ex);
        }
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            String json = value instanceof String text ? text : objectMapper.writeValueAsString(value);
            return json.length() > 60000 ? json.substring(0, 60000) : json;
        } catch (Exception ex) {
            return String.valueOf(value);
        }
    }

    private String clientIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            var request = attributes.getRequest();
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                return forwarded.split(",")[0].trim();
            }
            return request.getRemoteAddr();
        }
        return null;
    }
}

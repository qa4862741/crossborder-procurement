package com.crossborder.procurement.service;

import com.crossborder.procurement.domain.SystemSetting;
import com.crossborder.procurement.repo.SystemSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SettingService {

    public static final String PROCUREMENT_POLICY_CONFIGURED = "procurement.policy.configured";
    public static final String PROCUREMENT_POLICY_NOTE = "procurement.policy.note";
    public static final String PLATFORM_NAME = "platform.name";

    private final SystemSettingRepository repository;

    public String get(String key, String defaultValue) {
        return repository.findById(key).map(SystemSetting::getValue).orElse(defaultValue);
    }

    public boolean getBoolean(String key) {
        return Boolean.parseBoolean(get(key, "false"));
    }

    public Map<String, String> all() {
        Map<String, String> result = new LinkedHashMap<>();
        for (SystemSetting setting : repository.findAll()) {
            result.put(setting.getKey(), setting.getValue());
        }
        return result;
    }

    @Transactional
    public void set(String key, String value, Long actorId) {
        SystemSetting setting = repository.findById(key).orElseGet(() -> {
            SystemSetting created = new SystemSetting();
            created.setKey(key);
            return created;
        });
        setting.setValue(value);
        setting.setUpdatedAt(Instant.now());
        setting.setUpdatedBy(actorId);
        repository.save(setting);
    }
}

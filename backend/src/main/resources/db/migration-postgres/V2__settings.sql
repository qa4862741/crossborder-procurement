INSERT INTO system_setting (setting_key, setting_value, updated_at)
VALUES ('procurement.policy.configured', 'false', CURRENT_TIMESTAMP);

INSERT INTO system_setting (setting_key, setting_value, updated_at)
VALUES ('procurement.policy.note', '待业务确认 D05/D06：收款主体、订金尾款、核款、供应商结算、退款与采购放行条件。未确认前禁止标记已采购。', CURRENT_TIMESTAMP);

INSERT INTO system_setting (setting_key, setting_value, updated_at)
VALUES ('platform.name', '跨境代采平台', CURRENT_TIMESTAMP);

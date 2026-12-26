UPDATE system_setting
SET setting_value = '锐采 RiPick', updated_at = CURRENT_TIMESTAMP
WHERE setting_key = 'platform.name'
  AND setting_value IN ('跨境代采平台', '跨境代采');

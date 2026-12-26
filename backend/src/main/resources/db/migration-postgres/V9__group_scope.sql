-- Distinguish domestic (China) group buys from overseas group buys.
-- Historical rows default to OVERSEAS and keep their destination unchanged.
-- Domestic group buys always deliver inside China (CN) and are free of shipping fees.
ALTER TABLE group_buy ADD COLUMN scope VARCHAR(16) NOT NULL DEFAULT 'OVERSEAS';
ALTER TABLE group_buy ADD COLUMN shipping_fee DECIMAL(18,2) NOT NULL DEFAULT 0;
CREATE INDEX idx_group_scope ON group_buy (scope);

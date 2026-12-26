ALTER TABLE group_participation
    ADD COLUMN withdrawn_qty DECIMAL(18,2) NOT NULL DEFAULT 0;

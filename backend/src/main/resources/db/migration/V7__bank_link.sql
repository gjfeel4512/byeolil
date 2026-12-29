-- 은행에서 불러온 자산. 직접 적은 자산은 모두 NULL이다.
ALTER TABLE account ADD COLUMN bank_code VARCHAR(20);
ALTER TABLE account ADD COLUMN bank_key VARCHAR(30);   -- 가운데를 가린 계좌번호
ALTER TABLE account ADD COLUMN synced_at TIMESTAMP;
ALTER TABLE account ADD CONSTRAINT uq_account_bank UNIQUE (customer_id, bank_code, bank_key);

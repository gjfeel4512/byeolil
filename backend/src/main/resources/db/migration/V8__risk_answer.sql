-- 금융사기 위험 알림에 대한 본인의 답. 알림은 내역에서 매번 계산하므로 저장하지 않는다.
CREATE TABLE risk_answer (
    customer_id BIGINT      NOT NULL REFERENCES customer (id),
    risk_key    VARCHAR(60) NOT NULL,                 -- 내역 종류-번호-금액. 금액을 고치면 다시 묻는다
    status      VARCHAR(10) NOT NULL,                 -- SAFE / SUSPECT
    PRIMARY KEY (customer_id, risk_key)
);

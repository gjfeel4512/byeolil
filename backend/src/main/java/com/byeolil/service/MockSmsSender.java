package com.byeolil.service;

import com.byeolil.ByeolilProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** 모의 발송. 외부로 아무것도 보내지 않고 로그만 남긴다. */
@Component
public class MockSmsSender implements MessageSender {

    private static final Logger log = LoggerFactory.getLogger(MockSmsSender.class);
    private final String failFirstPrefix;

    public MockSmsSender(ByeolilProperties props) {
        this.failFirstPrefix = props.mockFailFirstPrefix();
    }

    @Override
    public void send(String idemKey, String phone, String body, int previousAttempts) {
        if (previousAttempts == 0 && phone.startsWith(failFirstPrefix)) {
            throw new IllegalStateException("통신사 응답 없음(모의 실패)");
        }
        log.info("[모의 문자] key={} 발송 완료", idemKey);
    }
}

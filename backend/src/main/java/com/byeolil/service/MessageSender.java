package com.byeolil.service;

public interface MessageSender {

    /** 실패하면 예외를 던진다. idemKey는 실제 연동 시 중복 발송을 막는 키로 넘긴다. */
    void send(String idemKey, String phone, String body, int previousAttempts);
}

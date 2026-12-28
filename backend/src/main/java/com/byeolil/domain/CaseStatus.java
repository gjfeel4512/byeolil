package com.byeolil.domain;

public enum CaseStatus {
    SELF_CHECK,          // 본인 응답 대기
    GUARDIAN_NOTIFIED,   // 보호자에게 알림
    RESOLVED_SAFE,       // 본인이 별일 없다고 응답
    CLOSED_BY_GUARDIAN,  // 보호자가 확인 완료
    CLOSED_NO_RESPONSE   // 무응답이지만 보호자 알림 대상이 아니어서 종료
}

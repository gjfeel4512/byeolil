package com.byeolil.domain;

/** 선언 순서가 우선순위다. 하루에 여러 규칙이 걸리면 앞의 것으로 확인을 요청한다. */
public enum RuleCode {
    HELP(true),   // 본인이 직접 도움 요청
    GAP(true),    // 평소보다 오래 무소비
    DROP(true),   // 최근 7일 소비 횟수 급감
    NIGHT(false), // 평소 없던 심야 결제
    SPIKE(false); // 평소와 다른 고액 결제

    /** 본인이 응답하지 않을 때 보호자에게 알릴 사유인가. 단순 고액·심야 소비는 사생활이므로 알리지 않는다. */
    private final boolean escalates;

    RuleCode(boolean escalates) {
        this.escalates = escalates;
    }

    public boolean escalates() {
        return escalates;
    }
}

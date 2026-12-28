package com.byeolil.money;

import java.time.LocalDateTime;

/** 달력의 한 줄. 카드 결제(CARD), 직접 적은 내역(MANUAL, 시각은 0시), 가족·연인 카드의 내 몫(SHARED)을 같은 모양으로 다룬다. */
public record Entry(Source source, long id, Kind kind, LocalDateTime at, long amount, String category, String title,
                    String memo) {

    public enum Source { CARD, MANUAL, SHARED }

    public enum Kind { EXPENSE, INCOME }
}

package com.byeolil.money;

import java.time.LocalDateTime;

/** 달력의 한 줄. 카드 결제(CARD)와 직접 적은 내역(MANUAL)을 같은 모양으로 다룬다. 직접 적은 내역은 시각이 0시다. */
public record Entry(Source source, long id, Kind kind, LocalDateTime at, long amount, String category, String title,
                    String memo) {

    public enum Source { CARD, MANUAL }

    public enum Kind { EXPENSE, INCOME }
}

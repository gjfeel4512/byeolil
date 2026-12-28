"""4단계: Isolation Forest로 같은 평가 기간을 탐지해 결과를 API로 보낸다.

- 학습에는 2026-09-28까지의 거래만 쓰고, 정답 라벨은 읽지 않는다.
- 각 날짜의 특성은 그날까지의 거래로만 계산한다(미래 정보 누출 방지).
- 기준 점수는 학습 기간 점수의 하위 2%로 미리 정했다. 평가 결과를 보고 고치지 않는다.
"""
import numpy as np
import pandas as pd
from sklearn.ensemble import IsolationForest

from load_data import DATA, post

START, TRAIN_END, EVAL_END = map(pd.Timestamp, ("2026-06-01", "2026-09-28", "2026-11-27"))
WARMUP = 28
ALERT_RATE = 0.02
FEATURES = ["gap_ratio", "count7_ratio", "amount7_ratio", "max_ratio", "night_excess"]


def features(g, days):
    """고객 한 명의 날짜별 특성. 모두 '그 사람의 평소' 대비 비율이라 고객끼리 섞어 학습할 수 있다."""
    day = g["occurredAt"].dt.normalize()
    count = g.groupby(day).size().reindex(days, fill_value=0)
    amount = g.groupby(day)["amount"].sum().reindex(days, fill_value=0)
    largest = g.groupby(day)["amount"].max().reindex(days, fill_value=0)
    night = g[g["occurredAt"].dt.hour < 5].groupby(day).size().reindex(days, fill_value=0)

    seen = pd.Series(np.where(count > 0, np.arange(len(days)), np.nan), index=days).ffill()
    gap = pd.Series(np.arange(len(days)), index=days) - seen
    past = lambda s: s.shift(7).rolling(90, min_periods=WARMUP - 7)  # 최근 7일은 '평소'에서 제외
    active_rate = past((count > 0).astype(float)).mean()
    usual_max = past(largest).quantile(0.95)
    return pd.DataFrame({
        "gap_ratio": gap * active_rate,
        "count7_ratio": count.rolling(7).sum() / (past(count).mean() * 7),
        "amount7_ratio": np.log1p(amount.rolling(7).sum() / (past(amount).mean() * 7)),
        "max_ratio": np.log1p(largest / usual_max),
        "night_excess": night - past(night).mean(),
    })


def main():
    tx = pd.read_csv(DATA / "transactions.csv", parse_dates=["occurredAt"])
    tx = tx[tx["occurredAt"] < EVAL_END + pd.Timedelta(days=1)]
    days = pd.date_range(START, EVAL_END)
    frame = pd.concat({cid: features(g, days) for cid, g in tx.groupby("customerId")}, names=["customerId", "date"])
    frame = frame.replace([np.inf, -np.inf], np.nan).dropna()
    date = frame.index.get_level_values("date")
    train, test = frame[date <= TRAIN_END], frame[date > TRAIN_END]

    model = IsolationForest(n_estimators=300, random_state=42).fit(train[FEATURES])
    threshold = np.quantile(model.score_samples(train[FEATURES]), ALERT_RATE)
    score = pd.Series(model.score_samples(test[FEATURES]), index=test.index)
    alerts = score[score < threshold]
    body = [{"customerId": int(c), "baseDate": d.date().isoformat(), "score": float(-s)}
            for (c, d), s in alerts.items()]
    print(f"학습 {len(train)}행, 평가 {len(test)}행, 알림 {len(body)}행")
    print("저장", post("/ml-scores", body))


if __name__ == "__main__":
    main()

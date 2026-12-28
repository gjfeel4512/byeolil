"""1단계: 가상 카드 거래 + 정답 라벨 생성 (표준 라이브러리만 사용, 시드 고정).

기간 구분
  학습   2026-06-01 ~ 2026-09-28 (이상 없음)
  평가   2026-09-29 ~ 2026-11-27 (이상 구간을 심고 라벨로 기록)
  시연   2026-11-28 ~ 2026-12-11 (화면에서 하루씩 진행. 평가에는 쓰지 않음)
"""
import csv
import json
import math
import random
from datetime import date, datetime, timedelta
from pathlib import Path

SEED = 20261128
OUT = Path(__file__).resolve().parent.parent / "data"
START, EVAL_START = date(2026, 6, 1), date(2026, 9, 29)
EVAL_END, END = date(2026, 11, 27), date(2026, 12, 11)

CATS = {  # 업종: (가맹점 예시, 중앙값 금액)
    "편의점": (["골목편의점", "역앞편의점"], 6500),
    "마트": (["우리동네마트", "햇살마트"], 32000),
    "식당": (["엄마손식당", "한그릇국밥"], 11000),
    "카페": (["모퉁이카페", "느린커피"], 5200),
    "교통": (["시내버스", "지하철"], 1500),
    "병원/약국": (["튼튼의원", "온누리약방"], 14000),
    "온라인쇼핑": (["바로몰", "모아샵"], 38000),
}
SENIOR_W = [2, 5, 3, 1, 3, 3, 0.5]
YOUNG_W = [5, 2, 5, 4, 5, 0.5, 2]
FAMILY = "김이박최정강조윤장임"
GIVEN_S = ["영자", "순희", "정호", "말순", "병철", "옥자", "상길", "춘자"]
GIVEN_Y = ["서준", "하은", "지우", "도현", "수아", "민재", "예린", "태오"]
REGIONS = ["서울 마포구", "서울 관악구", "부산 해운대구", "대구 수성구", "광주 북구", "대전 유성구"]


def poisson(r, lam):
    limit, k, p = math.exp(-lam), 0, 1.0
    while True:
        p *= r.random()
        if p <= limit:
            return k
        k += 1


def days(a, b):
    while a <= b:
        yield a
        a += timedelta(days=1)


def pick_window(r, lo, hi, length, used):
    """이미 잡힌 구간과 7일 이상 떨어진 구간을 고른다."""
    for _ in range(200):
        s = lo + timedelta(days=r.randrange((hi - lo).days - length + 2))
        e = s + timedelta(days=length - 1)
        if all(e + timedelta(days=7) < us or s > ue + timedelta(days=7) for us, ue in used):
            used.append((s, e))
            return s, e
    raise RuntimeError("구간 배치 실패")


def main():
    r = random.Random(SEED)
    customers, txs, labels = [], [], []
    seq = 0
    for cid in range(1, 61):
        senior = cid % 2 == 1
        birth = r.randint(1941, 1959) if senior else r.randint(1990, 2003)
        name = r.choice(FAMILY) + r.choice(GIVEN_S if senior else GIVEN_Y)
        # 하루 평균 결제 수: 사람마다 0.5~2.6건으로 크게 다르다
        rate = r.uniform(0.5, 1.6) if senior else r.uniform(0.9, 2.6)
        if cid == 1:
            name, birth, rate = "김영자", 1948, 1.5
        # 실제로 쓰이지 않는 형식(010-0000-xxxx)의 가상 번호
        guardians = [{"name": name[0] + ("민수" if senior else "미경"),
                      "relation": "자녀" if senior else "부모",
                      "phone": f"010-0000-{1000 + cid}"}]
        if cid % 3 == 1:
            guardians.append({"name": "이웃 박씨", "relation": "이웃", "phone": f"010-0000-{2000 + cid}"})
        customers.append({"id": cid, "name": name, "birthYear": birth, "region": r.choice(REGIONS),
                          "phone": f"010-0000-{cid:04d}", "guardians": guardians})

        used, episodes, trips = [], [], []
        if cid == 1:
            episodes.append(("STOP", date(2026, 11, 28), END))
            used.append((date(2026, 11, 20), END))
        elif cid % 2 == 0 or cid % 5 == 0:  # 평가 기간에 이상을 심을 고객
            n = 2 if cid % 4 == 0 else 1
            for _ in range(n):
                kind = r.choice(["STOP", "STOP", "DROP", "SPIKE", "NIGHT"])
                length = {"STOP": r.randint(5, 10), "DROP": r.randint(10, 14),
                          "SPIKE": r.randint(1, 3), "NIGHT": r.randint(3, 6)}[kind]
                s, e = pick_window(r, EVAL_START, EVAL_END, length, used)
                episodes.append((kind, s, e))
        # 정상인데 이상처럼 보이는 짧은 공백(여행, 현금 사용)
        for lo, hi in ((START, EVAL_START - timedelta(days=1)), (EVAL_START, EVAL_END)):
            for _ in range(2 if lo == START else 1):
                trips.append(pick_window(r, lo, hi, r.randint(2, 4), used))
        for kind, s, e in episodes:
            if s <= EVAL_END:
                labels.append({"customerId": cid, "type": kind, "startDate": s.isoformat(), "endDate": e.isoformat()})

        for d in days(START, END):
            if any(s <= d <= e for s, e in trips):
                continue
            ep = next((k for k, s, e in episodes if s <= d <= e), None)
            if ep == "STOP":
                continue
            lam = rate * (1.2 if d.weekday() >= 5 else 0.95) * (0.2 if ep == "DROP" else 1)
            n = poisson(r, lam)
            if ep == "SPIKE":
                n = max(n, 1)
            slots = [False] * n + ([True] * r.randint(2, 3) if ep == "NIGHT" else [])
            for i, night in enumerate(slots):
                cat = r.choices(list(CATS), SENIOR_W if senior else YOUNG_W)[0]
                shops, median = CATS[cat]
                amount = median * math.exp(r.gauss(0, 0.45))
                if ep == "SPIKE" and i == 0:
                    amount = r.uniform(500_000, 1_500_000)
                late = night or (not senior and r.random() < 0.02)
                hour = r.randint(1, 4) if late else min(22, max(7, round(r.gauss(14, 3.5))))
                at = datetime(d.year, d.month, d.day, hour, r.randrange(60), r.randrange(60))
                seq += 1
                txs.append({"externalId": f"TX{seq:07d}", "customerId": cid, "occurredAt": at.isoformat(),
                            "amount": int(round(amount, -2)), "category": cat, "merchant": r.choice(shops)})

    txs.sort(key=lambda t: (t["occurredAt"], t["externalId"]))
    OUT.mkdir(exist_ok=True)
    (OUT / "customers.json").write_text(json.dumps(customers, ensure_ascii=False, indent=1), encoding="utf-8")
    for name, rows in (("transactions.csv", txs), ("labels.csv", labels)):
        with open(OUT / name, "w", newline="", encoding="utf-8") as f:
            w = csv.DictWriter(f, fieldnames=rows[0])
            w.writeheader()
            w.writerows(rows)
    kinds = {k: sum(x["type"] == k for x in labels) for k in ("STOP", "DROP", "SPIKE", "NIGHT")}
    print(f"고객 {len(customers)}명, 거래 {len(txs)}건, 이상 구간 {len(labels)}개 {kinds}")


if __name__ == "__main__":
    main()

"""가상 자산과 예산 생성 (시드 고정). 거래 데이터와 난수를 나눠 써서 탐지 평가 결과에 영향을 주지 않는다."""
import csv
import json
import random
from collections import defaultdict
from pathlib import Path

DATA = Path(__file__).resolve().parent.parent / "data"


def main():
    r = random.Random(20261129)
    money = lambda lo, hi: round(r.uniform(lo, hi), -4)
    customers = json.loads((DATA / "customers.json").read_text(encoding="utf-8"))
    spent = defaultdict(int)
    with open(DATA / "transactions.csv", encoding="utf-8", newline="") as f:
        for t in csv.DictReader(f):
            if "2026-06" <= t["occurredAt"][:7] <= "2026-08":
                spent[int(t["customerId"])] += int(t["amount"])

    accounts, budgets = [], []
    for c in customers:
        senior = c["birthYear"] < 1970
        rows = [("CHECKING", "생활비 통장", money(400_000, 4_000_000)),
                ("SAVING", "비상금 통장", money(1_000_000, 9_000_000))]
        if senior:
            rows.append(("SAVING", "정기예금", money(10_000_000, 60_000_000)))
            if r.random() < 0.3:
                rows.append(("INVEST", "국채 펀드", money(2_000_000, 15_000_000)))
        else:
            rows.append(("SAVING", "주택청약", money(1_000_000, 12_000_000)))
            if r.random() < 0.6:
                rows.append(("INVEST", "주식 계좌", money(500_000, 20_000_000)))
            if r.random() < 0.5:
                rows.append(("LOAN", "전세자금대출", money(20_000_000, 90_000_000)))
        accounts += [{"customerId": c["id"], "type": t, "name": n, "balance": int(b)} for t, n, b in rows]
        # 예산: 6~8월 평균 소비에 조금 여유를 둔 값
        budgets.append({"customerId": c["id"], "amount": max(100_000, int(round(spent[c["id"]] / 3 * 1.05, -4)))})
    (DATA / "assets.json").write_text(json.dumps({"accounts": accounts, "budgets": budgets}, ensure_ascii=False,
                                                 indent=1), encoding="utf-8")
    print(f"자산 {len(accounts)}개, 예산 {len(budgets)}개")


if __name__ == "__main__":
    main()

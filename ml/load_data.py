"""2단계: 생성한 데이터를 수집 API로 적재하고, 과거 구간의 집계·규칙 탐지를 실행한다."""
import base64
import csv
import json
import os
import sys
import urllib.error
import urllib.request
from pathlib import Path

DATA = Path(__file__).resolve().parent.parent / "data"
API = "http://127.0.0.1:8080/api/ingest"


def secret(name):
    """환경변수(Docker)나 프로젝트의 .env(VS Code)에서 비밀번호를 읽는다."""
    env = DATA.parent / ".env"
    lines = env.read_text(encoding="utf-8").splitlines() if env.exists() else []
    saved = dict(x.split("=", 1) for x in lines if "=" in x and not x.startswith("#"))
    return os.environ.get(name) or saved.get(name, "").strip() or sys.exit(
        f"{name}이(가) 없습니다. .env.example을 .env로 복사하고 비밀번호를 정해 주세요.")


_LOGIN = f"admin:{secret('BYEOLIL_ADMIN_PASSWORD')}"
HEADERS = {"Content-Type": "application/json", "Authorization": "Basic " + base64.b64encode(_LOGIN.encode()).decode()}


def post(path, body):
    req = urllib.request.Request(API + path, json.dumps(body).encode(), HEADERS)
    try:
        with urllib.request.urlopen(req, timeout=120) as r:
            raw = r.read()
            return json.loads(raw) if raw else {}
    except urllib.error.HTTPError as e:
        sys.exit(f"{path} 실패 {e.code}: {e.read().decode()}")
    except urllib.error.URLError as e:
        sys.exit(f"백엔드에 연결할 수 없습니다. 먼저 실행해 주세요. ({e.reason})")


def rows(name):
    with open(DATA / name, encoding="utf-8", newline="") as f:
        return list(csv.DictReader(f))


def main():
    print("고객", post("/customers", json.loads((DATA / "customers.json").read_text(encoding="utf-8"))))
    txs = [{**t, "customerId": int(t["customerId"]), "amount": int(t["amount"])} for t in rows("transactions.csv")]
    inserted = sum(post("/transactions", {"transactions": txs[i:i + 1000]})["inserted"]
                   for i in range(0, len(txs), 1000))
    print(f"거래 {len(txs)}건 중 {inserted}건 새로 저장")
    post("/labels", [{**x, "customerId": int(x["customerId"])} for x in rows("labels.csv")])
    print("규칙 탐지", post("/finish", {"dataStart": "2026-06-01", "evalStart": "2026-09-29",
                                    "evalEnd": "2026-11-27", "dataEnd": "2026-12-11"}))


if __name__ == "__main__":
    main()

"""시연용 로그인 계정과 가족·연인 카드를 적재한다. 이미 있으면 건너뛴다. --password: 비밀번호만 .env 값으로 맞춘다."""
import json
import sys

from load_data import DATA, post, secret

password = {"password": secret("BYEOLIL_DEMO_PASSWORD")}
if "--password" not in sys.argv:
    print("회원", post("/members", password | json.loads((DATA / "members.json").read_text(encoding="utf-8"))))
print("비밀번호", post("/password", password))

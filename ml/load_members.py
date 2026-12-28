"""시연용 로그인 계정과 가족·연인 카드를 적재한다. 이미 있으면 건너뛴다."""
import json

from load_data import DATA, post

print("회원", post("/members", json.loads((DATA / "members.json").read_text(encoding="utf-8"))))

"""가상 자산과 예산을 적재한다. 이미 있는 값은 바꾸지 않는다."""
import json

from load_data import DATA, post

print("자산", post("/assets", json.loads((DATA / "assets.json").read_text(encoding="utf-8"))))

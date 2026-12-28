"""데이터 준비를 한 번에: 파이썬 환경 → 가상 데이터 → 적재 → ML 비교. 여러 번 실행해도 된다."""
import subprocess
import sys
import time
import urllib.error
import urllib.request
import venv
from pathlib import Path

ML = Path(__file__).resolve().parent
ENV = Path.home() / ".byeolil" / "venv"  # OneDrive 밖에 둔다
PY = ENV / ("Scripts/python.exe" if sys.platform == "win32" else "bin/python")


def run(*args):
    if subprocess.call([str(a) for a in args]) != 0:
        sys.exit(1)


def wait_backend():
    for i in range(120):
        try:
            urllib.request.urlopen("http://127.0.0.1:8080/api/customers", timeout=3).close()
            return
        except urllib.error.HTTPError:
            return  # 로그인하라는 응답이면 이미 켜진 것이다
        except (urllib.error.URLError, OSError):
            if i == 0:
                print("백엔드가 켜지기를 기다리는 중...", flush=True)
            time.sleep(1)
    sys.exit("백엔드가 켜지지 않았습니다. '1. 백엔드' 작업을 먼저 실행해 주세요.")


if not PY.exists():
    print("파이썬 환경을 만드는 중...", flush=True)
    venv.create(ENV, with_pip=True)
run(PY, "-m", "pip", "install", "-q", "--disable-pip-version-check", "-r", ML / "requirements.txt")
run(PY, "-X", "utf8", ML / "generate_data.py")
run(PY, "-X", "utf8", ML / "generate_assets.py")
wait_backend()
run(PY, "-X", "utf8", ML / "load_data.py")
run(PY, "-X", "utf8", ML / "detect.py")
run(PY, "-X", "utf8", ML / "load_assets.py")
run(PY, "-X", "utf8", ML / "load_members.py")
print("완료: http://localhost:5173")

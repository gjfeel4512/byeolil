#!/bin/sh
# 단계마다 처음 한 번만 넣는다. 표시 파일은 DB와 같은 볼륨에 있어 볼륨을 지우면 함께 사라진다.
set -e
if [ ! -f /state/.seeded ]; then
  python ml/load_data.py
  python ml/detect.py
  touch /state/.seeded
fi
if [ ! -f /state/.assets ]; then
  python ml/load_assets.py
  touch /state/.assets
fi
if [ ! -f /state/.members ]; then
  python ml/load_members.py
  touch /state/.members
fi
python ml/load_members.py --password
echo "데이터 준비 완료"

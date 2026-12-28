#!/bin/sh
# 처음 한 번만 데이터를 넣는다. 표시 파일은 DB와 같은 볼륨에 있어 볼륨을 지우면 함께 사라진다.
set -e
if [ -f /state/.seeded ]; then
  echo "데이터가 이미 있어 건너뜁니다."
  exit 0
fi
python ml/load_data.py
python ml/detect.py
touch /state/.seeded

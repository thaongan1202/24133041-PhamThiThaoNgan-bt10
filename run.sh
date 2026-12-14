#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

if [ ! -f .env ]; then
  ./setup.sh
fi

echo "Đang build và khởi chạy ứng dụng tại http://localhost:8005/login ..."
./mvnw -B -ntp spring-boot:run

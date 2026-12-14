#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

if [ ! -f .env ]; then
  echo "[1/2] Tạo file .env từ .env.example với khóa JWT ngẫu nhiên..."
  SECRET=$(openssl rand -base64 32)
  sed "s|^JWT_SECRET=.*|JWT_SECRET=${SECRET}|" .env.example > .env
  echo "  -> Đã tạo .env"
else
  echo "[1/2] File .env đã tồn tại."
fi

echo "[2/2] Nếu MySQL đang chạy, vui lòng đảm bảo đã import database/schema.sql (hoặc bật createDatabaseIfNotExist=true trong .env)."
echo "Hoàn tất chuẩn bị môi trường! Chạy ./run.sh để khởi động ứng dụng."

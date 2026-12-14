param(
    [string]$DbUser = 'root',
    [string]$DbPassword = ''
)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

if (-not (Test-Path '.env')) {
    Write-Host "[1/3] Khởi tạo file cấu hình .env..." -ForegroundColor Cyan
    $bytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    $secret = [Convert]::ToBase64String($bytes)

    $content = @(
        'SERVER_PORT=8005',
        'DB_URL=jdbc:mysql://localhost:3306/tuan10_jwt_nimbus?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh&characterEncoding=UTF-8',
        "DB_USERNAME=$DbUser",
        "DB_PASSWORD=$DbPassword",
        "JWT_SECRET=$secret",
        'JWT_EXPIRATION=3600000',
        'JWT_REFRESH_EXPIRATION=604800000'
    )
    [System.IO.File]::WriteAllLines((Join-Path $PSScriptRoot '.env'), $content, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "  -> Đã tạo file .env với khóa bí mật JWT 32 bytes Base64." -ForegroundColor Green
} else {
    Write-Host "[1/3] File .env đã tồn tại, giữ nguyên cấu hình." -ForegroundColor Green
}

Write-Host "[2/3] Vui lòng đảm bảo MySQL 8 đang chạy và import database/schema.sql nếu cần." -ForegroundColor Yellow
Write-Host "[3/3] Hoàn tất chuẩn bị môi trường!" -ForegroundColor Green

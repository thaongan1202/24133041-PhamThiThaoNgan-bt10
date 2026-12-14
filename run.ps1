$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

if (-not (Test-Path '.env')) {
    & ./setup.ps1
}

Write-Host "Đang build dự án..." -ForegroundColor Cyan
& ./mvnw.cmd -B -ntp package -DskipTests
if ($LASTEXITCODE -ne 0) { throw 'Build failed.' }

Write-Host "Khởi động ứng dụng tại http://localhost:8005/login ..." -ForegroundColor Green
java -jar target/24133041_PhamThiThaoNgan_JWT_Nimbus-1.0.0.jar

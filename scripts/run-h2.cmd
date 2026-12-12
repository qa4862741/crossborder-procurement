@echo off
setlocal
cd /d "%~dp0..\backend"
if "%JWT_SECRET%"=="" set JWT_SECRET=dev-only-change-me-crossborder-procurement-secret-key-2026
call mvn spring-boot:run

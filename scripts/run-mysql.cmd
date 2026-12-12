@echo off
setlocal
cd /d "%~dp0..\backend"
if "%DB_HOST%"=="" set DB_HOST=127.0.0.1
if "%DB_PORT%"=="" set DB_PORT=3306
if "%DB_NAME%"=="" set DB_NAME=procurement
if "%DB_USER%"=="" set DB_USER=procurement
if "%DB_PASSWORD%"=="" set DB_PASSWORD=procurement
if "%JWT_SECRET%"=="" set JWT_SECRET=change-me-to-a-32-byte-or-longer-random-secret
call mvn spring-boot:run -Dspring-boot.run.profiles=mysql

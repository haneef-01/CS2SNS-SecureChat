@echo off
rem Creates the TLS certificate files (Windows). Usage: make-certs.bat [server-ip]
setlocal
cd /d "%~dp0"
if "%CHAT_STORE_PASS%"=="" (set "PASS=changeit") else (set "PASS=%CHAT_STORE_PASS%")
set "SAN=dns:localhost,ip:127.0.0.1"
if not "%~1"=="" set "SAN=%SAN%,ip:%~1"
if not exist certs mkdir certs
del /q certs\server-keystore.p12 certs\server.cer certs\client-truststore.p12 2>nul
keytool -genkeypair -alias chatserver -keyalg RSA -keysize 2048 -validity 365 -dname "CN=SecureChat Server, OU=CS2SNS, O=SecureChat Group, C=GB" -ext "SAN=%SAN%" -keystore certs\server-keystore.p12 -storetype PKCS12 -storepass %PASS%
keytool -exportcert -alias chatserver -keystore certs\server-keystore.p12 -storepass %PASS% -file certs\server.cer
keytool -importcert -noprompt -alias chatserver -file certs\server.cer -keystore certs\client-truststore.p12 -storetype PKCS12 -storepass %PASS%
echo Certificates created in certs\ (SAN: %SAN%)

@echo off
rem Starts a chat client with TLS (Windows). Usage: run-client.bat [host] [port] [--plain]
cd /d "%~dp0"
if "%CHAT_STORE_PASS%"=="" (set "PASS=changeit") else (set "PASS=%CHAT_STORE_PASS%")
java -Djavax.net.ssl.trustStore=certs\client-truststore.p12 -Djavax.net.ssl.trustStorePassword=%PASS% -cp out chat.client.ChatClient %*

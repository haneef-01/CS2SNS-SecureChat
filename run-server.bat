@echo off
rem Starts the chat server with TLS (Windows). Usage: run-server.bat [port] [--plain]
cd /d "%~dp0"
if "%CHAT_STORE_PASS%"=="" (set "PASS=changeit") else (set "PASS=%CHAT_STORE_PASS%")
java -Djavax.net.ssl.keyStore=certs\server-keystore.p12 -Djavax.net.ssl.keyStorePassword=%PASS% -cp out chat.server.ChatServer %*

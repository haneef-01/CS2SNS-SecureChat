@echo off
rem Manages chat accounts (Windows). Usage: add-user.bat <username>   (or: list ^| remove <username>)
cd /d "%~dp0"
if /i "%~1"=="list" goto passthru
if /i "%~1"=="remove" goto passthru
java -cp out chat.server.UserAdmin add %*
goto :eof
:passthru
java -cp out chat.server.UserAdmin %*

@echo off
rem Compiles all sources into .\out (Windows)
cd /d "%~dp0"
if not exist out mkdir out
javac -d out src\chat\common\*.java src\chat\server\*.java src\chat\client\*.java && echo Build OK

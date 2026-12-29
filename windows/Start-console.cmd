@echo off
cd /d "%~dp0"
runtime\bin\java.exe -Djava.awt.headless=true -Xmx768m -cp "classes;lib/*" studio.north.fpv.Desktop
if errorlevel 1 pause

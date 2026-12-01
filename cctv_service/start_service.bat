@echo off
title Fall Detection - Real-time CCTV AI Monitoring Service
cd /d "%~dp0"
echo ============================================================
echo   Real-Time CCTV AI Fall Detection & Live Streaming Service
echo ============================================================
if exist "C:\Users\ADMIN\Python311\python.exe" (
    "C:\Users\ADMIN\Python311\python.exe" main.py
) else (
    python main.py
)
pause

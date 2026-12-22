@echo off
powershell -NoProfile -Command "Write-Output ('Current server local time: ' + (Get-Date -Format 'yyyy-MM-dd HH:mm:ss'))"

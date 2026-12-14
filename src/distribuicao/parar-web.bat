@echo off
rem Inventy Stamp - para o SERVIDOR WEB DE DEMANDAS.
rem Fecha somente o Java do servidor web; o app desktop continua aberto.
powershell -NoProfile -Command "$p = Get-CimInstance Win32_Process | Where-Object { $_.Name -eq 'java.exe' -and $_.CommandLine -like '*com.inventystamp.web.ServidorWeb*' }; if ($p) { $p | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }; Write-Host 'Servidor web parado.' } else { Write-Host 'O servidor web nao estava rodando.' }"
pause

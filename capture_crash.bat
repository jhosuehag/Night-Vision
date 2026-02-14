@echo off
echo ===============================================
echo Night Screen - Captura de Logs de Crash
echo ===============================================
echo.
echo INSTRUCCIONES:
echo 1. Asegurate de que tu telefono este conectado via USB
echo 2. Abre la app Night Screen en tu telefono
echo 3. Presiona START (deja que se crashee)
echo 4. Presiona ENTER en esta ventana
echo.
pause
echo.
echo Capturando logs...
adb logcat -d > full_log.txt
echo.
echo Logs guardados en: full_log.txt
echo.
echo Buscando errores...
findstr /i "nightscreen jhosue exception fatal crash error" full_log.txt > filtered_log.txt
echo.
echo Errores filtrados guardados en: filtered_log.txt
echo.
pause

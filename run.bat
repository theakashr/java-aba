@echo off
setlocal
cd /d "%~dp0"

if not exist "out\smarthome\Main.class" (
    call build.bat
    if errorlevel 1 exit /b 1
)

set "JAVA_CMD=javaw"
if exist "C:\Program Files\Android\Android Studio\jbr\bin\javaw.exe" (
    set "JAVA_CMD=C:\Program Files\Android\Android Studio\jbr\bin\javaw.exe"
)

start "" "%JAVA_CMD%" -cp out smarthome.Main
endlocal

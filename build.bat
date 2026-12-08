@echo off
setlocal
cd /d "%~dp0"

set "JAVAC_CMD=javac"
where javac >nul 2>&1
if errorlevel 1 (
    if exist "C:\Program Files\Android\Android Studio\jbr\bin\javac.exe" (
        set "JAVAC_CMD=C:\Program Files\Android\Android Studio\jbr\bin\javac.exe"
    ) else (
        echo Could not find javac on PATH or in Android Studio JBR.
        exit /b 1
    )
)

if exist "out" rmdir /s /q "out"
mkdir "out"
dir /s /b "src\*.java" > sources.txt
"%JAVAC_CMD%" --release 8 -Xlint:-options -encoding UTF-8 -d out @sources.txt
set "ERR=%ERRORLEVEL%"
del sources.txt
if %ERR% neq 0 (
    echo Build failed!
    exit /b %ERR%
)
echo Build succeeded! Output in out\
endlocal

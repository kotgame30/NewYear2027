@echo off
setlocal
cd /d "%~dp0runtime-white-forest" || exit /b 1
set "JAVA=%~dp0..\jdk-21.0.13.1+2\bin\java.exe"
if not exist "%JAVA%" set "JAVA=%JAVA_21_HOME%\bin\java.exe"
if not exist "%JAVA%" set "JAVA=%JAVA_HOME%\bin\java.exe"
if not exist "%JAVA%" set "JAVA=java.exe"
"%JAVA%" "..\CheckLocal.java"
if errorlevel 1 goto failed
"%JAVA%" -Dfrost.lodge=false -Dfrost.magpie=true -Dfrost.snowTheatre=true -Dfrost.fjord=true -Xms512m -Xmx6g -XX:ActiveProcessorCount=6 -Dfile.encoding=UTF-8 -Dfrost.greenMerchant=true -Dfrost.banya=true -Dfrost.crowTower=true -Dfrost.walrus=true -Dfrost.beaver=true -Dfrost.expand5500=true "@libraries/net/neoforged/neoforge/21.1.268/win_args.txt" nogui
if errorlevel 1 goto failed
exit /b 0
:failed
echo Local startup failed. Check the message above.
pause
exit /b 1

@echo off
setlocal
cd /d "%~dp0" || exit /b 1
set "D03Java=java.exe"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "D03Java=%JAVA_HOME%\bin\java.exe"
if defined JAVA_21_HOME if exist "%JAVA_21_HOME%\bin\java.exe" set "D03Java=%JAVA_21_HOME%\bin\java.exe"
if exist "java-local.txt" set /p "D03Java="<"java-local.txt"
"%D03Java%" -Dfile.encoding=UTF-8 -XX:ActiveProcessorCount=2 -Xmx192M LaunchGlassier.java %*
if not errorlevel 1 exit /b 0
if not "%D03QA%"=="1" pause
exit /b 1

@echo off
setlocal
cd /d "%~dp0" || exit /b 1
set "jdkBin="
if exist "%JAVA_HOME%\bin\javac.exe" set "jdkBin=%JAVA_HOME%\bin"
if not defined jdkBin for /f "delims=" %%J in ('where javac.exe 2^>nul') do if not defined jdkBin set "jdkBin=%%~dpJ."
if not defined jdkBin for /d %%J in ("D:\eclipse\plugins\org.eclipse.justj.openjdk*") do if exist "%%J\jre\bin\javac.exe" set "jdkBin=%%J\jre\bin"
if not defined jdkBin (
    echo Please install JDK 17 or newer and set JAVA_HOME.
    exit /b 1
)
if not exist out mkdir out
"%jdkBin%\javac.exe" --release 17 -encoding UTF-8 -cp "lib/*" -d out src\campustrade\*.java
if errorlevel 1 exit /b 1
if /i "%~1"=="--test" goto test
"%jdkBin%\java.exe" -Dfile.encoding=UTF-8 -cp "out;lib/*" campustrade.demo
exit /b %errorlevel%

:test
"%jdkBin%\javac.exe" --release 17 -encoding UTF-8 -cp "out;lib/*" -d out test\campustrade\*.java
if errorlevel 1 exit /b 1
"%jdkBin%\java.exe" -Dfile.encoding=UTF-8 -cp "out;lib/*" org.junit.runner.JUnitCore campustrade.TeamSimTest
exit /b %errorlevel%

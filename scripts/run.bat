@echo off
REM ---------------------------------------------------------------
REM Starts BarangayConnect from the built JAR.
REM Run scripts\build.bat first if target\BarangayConnect.jar is missing.
REM
REM Database settings are read from barangayconnect.properties in the
REM project folder, or from a .env file (see .env.example).
REM ---------------------------------------------------------------
cd /d "%~dp0.."

if not exist target\BarangayConnect.jar (
    echo target\BarangayConnect.jar not found. Run scripts\build.bat first.
    exit /b 1
)

REM Load KEY=VALUE lines from .env (lines starting with # are ignored).
if exist .env (
    for /f "usebackq eol=# tokens=1,* delims==" %%A in (".env") do set "%%A=%%B"
)

java -jar target\BarangayConnect.jar

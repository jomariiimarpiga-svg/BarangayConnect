@echo off
REM ---------------------------------------------------------------
REM Builds BarangayConnect: runs all tests, then creates
REM target\BarangayConnect.jar (one runnable JAR with dependencies).
REM Requirements: JDK 21 and Maven on the PATH.
REM ---------------------------------------------------------------
cd /d "%~dp0.."

call mvn clean package
if errorlevel 1 (
    echo.
    echo BUILD FAILED. See the messages above.
    exit /b 1
)
echo.
echo Build complete: target\BarangayConnect.jar

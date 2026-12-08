@echo off
REM ---------------------------------------------------------------
REM Creates the BarangayConnect database and loads the sample data.
REM WARNING: this deletes all existing BarangayConnect data.
REM
REM Requires the MySQL command-line client (mysql.exe) on the PATH,
REM e.g. C:\Program Files\MySQL\MySQL Server 8.0\bin
REM You will be asked for the MySQL root password twice.
REM ---------------------------------------------------------------
cd /d "%~dp0.."

echo This will DELETE and recreate the barangayconnect database.
set /p CONFIRM=Type YES to continue:
if /i not "%CONFIRM%"=="YES" exit /b 0

mysql -u root -p < database\schema.sql
if errorlevel 1 exit /b 1
mysql -u root -p barangayconnect < database\sample_data.sql
if errorlevel 1 exit /b 1

echo.
echo Database ready. Demo logins: admin / Admin@123 and resident1 / Resident@123

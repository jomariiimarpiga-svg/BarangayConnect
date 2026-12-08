@echo off
REM ---------------------------------------------------------------
REM Creates a Windows installer (.exe) for BarangayConnect with JPackage.
REM
REM Requirements:
REM   - JDK 21 (jpackage is included in the JDK's bin folder)
REM   - Maven
REM   - WiX Toolset 3.x (needed by jpackage to build .exe/.msi installers)
REM     https://wixtoolset.org  (add its bin folder to the PATH)
REM
REM Without WiX, use:  scripts\package.bat app-image
REM which creates a ready-to-run folder instead of an installer.
REM
REM MySQL is NOT included: each computer must reach a MySQL 8 server
REM and have a barangayconnect.properties file (see README.md).
REM ---------------------------------------------------------------
cd /d "%~dp0.."

set PACKAGE_TYPE=exe
if not "%~1"=="" set PACKAGE_TYPE=%~1

call mvn clean package -DskipTests
if errorlevel 1 exit /b 1

REM jpackage copies everything in the input folder, so give it only the JAR.
if exist target\jpackage-input rmdir /s /q target\jpackage-input
mkdir target\jpackage-input
copy target\BarangayConnect.jar target\jpackage-input\ >nul

if "%PACKAGE_TYPE%"=="app-image" (
    jpackage --type app-image ^
        --input target\jpackage-input ^
        --main-jar BarangayConnect.jar ^
        --main-class com.barangayconnect.Main ^
        --name BarangayConnect ^
        --app-version 1.0.0 ^
        --vendor "BarangayConnect" ^
        --dest dist
) else (
    jpackage --type %PACKAGE_TYPE% ^
        --input target\jpackage-input ^
        --main-jar BarangayConnect.jar ^
        --main-class com.barangayconnect.Main ^
        --name BarangayConnect ^
        --app-version 1.0.0 ^
        --vendor "BarangayConnect" ^
        --description "Barangay Service Request and Complaint Management System" ^
        --win-menu --win-shortcut --win-dir-chooser ^
        --dest dist
)
if errorlevel 1 (
    echo.
    echo JPackage failed. For .exe/.msi installers, install WiX Toolset 3.x,
    echo or run:  scripts\package.bat app-image
    exit /b 1
)
echo.
echo Package created in the dist folder.

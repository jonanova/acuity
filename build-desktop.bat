@echo off
REM Build script for Acuity desktop executable
REM Run this from E:\Documents\Projekte\acuity

set PROJECT_DIR=%~dp0
cd /d "%PROJECT_DIR%"

echo ==========================================
echo Acuity Desktop Build Script
echo ==========================================
echo.

REM Check if gradlew.bat exists
if not exist "gradlew.bat" (
    echo Gradle wrapper not found. Creating wrapper...
    echo.

    REM Create gradle wrapper directory
    if not exist "gradle\wrapper" mkdir gradle\wrapper

    REM Create gradle-wrapper.properties
    echo distributionBase=GRADLE_USER_HOME > gradle\wrapper\gradle-wrapper.properties
    echo distributionPath=wrapper/dists >> gradle\wrapper\gradle-wrapper.properties
    echo distributionUrl=https\://services.gradle.org/distributions/gradle-8.5-bin.zip >> gradle\wrapper\gradle-wrapper.properties
    echo zipStoreBase=GRADLE_USER_HOME >> gradle\wrapper\gradle-wrapper.properties
    echo zipStorePath=wrapper/dists >> gradle\wrapper\gradle-wrapper.properties

    echo Created gradle/wrapper/gradle-wrapper.properties
    echo.

    REM Try to generate gradlew.bat using local gradle install
    echo Checking for Gradle installation...
    gradle --version >nul 2>nul
    if %errorlevel% equ 0 (
        echo Gradle found. Generating wrapper...
        gradle wrapper --gradle-version 8.5
        if %errorlevel% neq 0 (
            echo ERROR: Failed to generate Gradle wrapper.
            pause
            exit /b 1
        )
    ) else (
        echo.
        echo ERROR: Gradle not found in PATH.
        echo Please install Gradle first, then run this script again.
        echo.
        echo Options:
        echo   1. scoop install gradle
        echo   2. choco install gradle
        echo   3. Download from https://gradle.org/releases/
        echo.
        pause
        exit /b 1
    )
)

echo.
echo Building desktop executable...
echo.

gradlew.bat :desktop:packageRelease

if %errorlevel% neq 0 (
    echo.
    echo ==========================================
    echo BUILD FAILED
    echo ==========================================
    pause
    exit /b 1
)

echo.
echo ==========================================
if exist "dist\main\app\Acuity\Acuity.exe" (
    echo SUCCESS: Executable created at:
    echo   dist\main\app\Acuity\Acuity.exe
) else (
    echo Build completed but executable not found at expected location.
    echo Check dist/ directory.
)
echo ==========================================
echo.
pause
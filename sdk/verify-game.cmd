@echo off
setlocal EnableExtensions DisableDelayedExpansion
cd /d "%~dp0.." || exit /b 1
powershell.exe -NoProfile -NonInteractive -Command "$ErrorActionPreference='Stop'; $hash,$file=((Get-Content -Raw -LiteralPath 'sdk/rom-motion-0.2.0.sha256').Trim() -split '\s+',2); if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $hash) { throw 'Invalid ROM Motion AAR' }; Write-Output 'PASS ROM Motion 0.2.0 SHA-256'" || exit /b 1
if "%~1"=="" exit /b 0
if /i not "%~1"=="example" exit /b 2
if not defined JAVA_HOME set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
if not defined ANDROID_HOME set "ANDROID_HOME=%ANDROID_SDK_ROOT%"
if not defined ANDROID_HOME set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
set "JAR=%ANDROID_HOME%\platforms\android-36.1\android.jar"
if not exist "%JAR%" (
    echo Check ANDROID_HOME and Android Platform 36.1
    exit /b 1
)
if not exist "build\example" mkdir "build\example"
cd build\example || exit /b 1
"%JAVA_HOME%\bin\jar.exe" xf "..\rom-motion-0.2.0.aar" classes.jar || exit /b 1
"%JAVA_HOME%\bin\javac.exe" --release 11 -encoding UTF-8 -classpath "%JAR%;classes.jar" -d . "..\..\sdk\example\PlayerInput.java" || exit /b 1
echo PASS PlayerInput.java

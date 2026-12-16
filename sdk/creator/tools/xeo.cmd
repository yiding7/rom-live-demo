@echo off
setlocal EnableExtensions DisableDelayedExpansion
cd /d "%~dp0.." || exit /b 1
set "PYTHONUTF8=1"
set "PYTHONIOENCODING=utf-8"
set "XEO_PY=%CD%\.local\toolchain\python"
if exist "%XEO_PY%\python.exe" goto local
py -3 -c "import sys;sys.exit(sys.version_info < (3,9))" >nul 2>&1
if not errorlevel 1 goto launcher
where.exe python.exe 2>nul | findstr.exe /i /v "WindowsApps" >nul
if errorlevel 1 goto missing
python.exe -c "import sys;sys.exit(sys.version_info < (3,9))" >nul 2>&1
if errorlevel 1 goto missing
python.exe -X utf8 -B tools\xeo.py %*
exit /b %errorlevel%
:launcher
py -3 -X utf8 -B tools\xeo.py %*
exit /b %errorlevel%
:missing
if /i "%~1"=="prepare" goto install
echo NEEDS_SETUP - Python 3.9+ missing. Run tools\xeo.cmd prepare
exit /b 3
:install
if exist "%XEO_PY%" exit /b 1
if not exist ".local\toolchain" mkdir ".local\toolchain"
set "XEO_ZIP=%CD%\.local\toolchain\python-3.12.10-embed-amd64.zip"
curl.exe -fLsS --retry 2 --proto "=https" --proto-redir "=https" -o "%XEO_ZIP%" "https://www.python.org/ftp/python/3.12.10/python-3.12.10-embed-amd64.zip" || exit /b 1
powershell.exe -NoProfile -NonInteractive -Command "$ErrorActionPreference='Stop'; if ((Get-FileHash -LiteralPath $env:XEO_ZIP -Algorithm SHA256).Hash -ne '4acbed6dd1c744b0376e3b1cf57ce906f9dc9e95e68824584c8099a63025a3c3') { throw 'Bad Python SHA-256' }; Expand-Archive -LiteralPath $env:XEO_ZIP -DestinationPath $env:XEO_PY" || exit /b 1
:local
"%XEO_PY%\python.exe" -X utf8 -B tools\xeo.py %*
exit /b %errorlevel%

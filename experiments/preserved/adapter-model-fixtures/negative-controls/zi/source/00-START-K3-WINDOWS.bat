@echo off
setlocal EnableExtensions DisableDelayedExpansion
cd /d "%~dp0"
set "K3_ROOT=%~dp0"
set "WORK=%~dp0k3-work"
set "MDK_URL=https://github.com/NeoForgeMDKs/MDK-26.3-ModDevGradle/archive/refs/heads/main.zip"
set "RC=1"
set "K3_BUILD_ONLY=0"
set "K3_PHASE=1"
title SimBlockTower I0.18zi - M1.2 mixed capacity
>"%K3_ROOT%k3-launcher.log" echo K3 START %date% %time%
echo M1.2 STANDARD mixed capacity, preflight obstruction and measured travel. Not full M1.2 acceptance.
echo Requires JDK25, Minecraft26.3/NeoForge26.3.0.103.
echo Create ONE new Creative Superflat world in this test client. Any name.
echo Test starts after 10 seconds, reports progress, closes and exports automatically.
echo One session only. Never use an existing save.
echo Use --build-only for compile without starting the client.
powershell -NoProfile -ExecutionPolicy Bypass -File "%K3_ROOT%CHECK-K3-PACKAGE.ps1" >"%K3_ROOT%k3-preflight.log" 2>&1
if errorlevel 1 goto :failed
where java >nul 2>nul
if errorlevel 1 goto :failed
java -version >"%K3_ROOT%k3-java.log" 2>&1
if errorlevel 1 goto :failed
findstr /r /c:"version .25" "%K3_ROOT%k3-java.log" >nul
if errorlevel 1 (
  echo JDK25 must be on PATH. See k3-java.log.
  goto :failed
)
if exist "%WORK%\gradlew.bat" (
  if not exist "%WORK%\.sbt-k3-work" goto :failed
  goto :template_ready
)
if exist "%WORK%" goto :failed
echo Preparing isolated NeoForge MDK...
powershell -NoProfile -ExecutionPolicy Bypass -File "%K3_ROOT%PREPARE-K3-MDK.ps1" >"%K3_ROOT%k3-setup.log" 2>&1
if errorlevel 1 goto :failed
:template_ready
if not exist "%WORK%\.sbt-k3-work" goto :failed
if not exist "%WORK%\gradlew.bat" goto :failed
rem This is a package-owned working copy only. Do not copy or delete any user save.
if exist "%WORK%\src\main\java" rmdir /s /q "%WORK%\src\main\java"
if exist "%WORK%\src\main\resources" rmdir /s /q "%WORK%\src\main\resources"
xcopy /e /i /y "%K3_ROOT%src\main\java" "%WORK%\src\main\java" >nul
if errorlevel 1 goto :failed
xcopy /e /i /y "%K3_ROOT%src\main\resources" "%WORK%\src\main\resources" >nul
if errorlevel 1 goto :failed
if not exist "%WORK%\src\main\templates\META-INF" mkdir "%WORK%\src\main\templates\META-INF"
copy /y "%K3_ROOT%src\main\templates\META-INF\neoforge.mods.toml" "%WORK%\src\main\templates\META-INF\neoforge.mods.toml" >nul
if errorlevel 1 goto :failed
copy /y "%K3_ROOT%gradle.properties" "%WORK%\gradle.properties" >nul
if errorlevel 1 goto :failed
cd /d "%WORK%"
echo Building exact candidate; see k3-build.log.
call gradlew.bat build --no-daemon >"%K3_ROOT%k3-build.log" 2>&1
if errorlevel 1 goto :failed
>>"%K3_ROOT%k3-launcher.log" echo BUILD_EXIT=0
if /i "%~1"=="--build-only" (
  set "K3_BUILD_ONLY=1"
  goto :success
)
powershell -NoProfile -ExecutionPolicy Bypass -File "%K3_ROOT%CONFIGURE-TEST-CLIENT.ps1" -RunDirectory "%WORK%\run" >"%K3_ROOT%k3-options.log" 2>&1
if errorlevel 1 goto :failed
echo Create ONE new Creative Superflat world. Keep the default name if desired.
echo The single session starts automatically. Do not pause, tab out or interact until it finishes.
call gradlew.bat runClient --no-daemon >"%K3_ROOT%k3-client.log" 2>&1
if errorlevel 1 goto :failed
>>"%K3_ROOT%k3-launcher.log" echo CLIENT_EXIT=0
:success
set "RC=0"
>>"%K3_ROOT%k3-launcher.log" echo CLIENT_OR_BUILD_EXIT=0; checking terminal evidence separately.
goto :export
:failed
>>"%K3_ROOT%k3-launcher.log" echo CLIENT_OR_BUILD_EXIT=1; check logs; no acceptance implied.
echo Build/setup/client failed or refused. Send diagnostic export.
:export
cd /d "%K3_ROOT%"
set "K3_PROCESS_EXIT=%RC%"
>>"%K3_ROOT%k3-launcher.log" echo PROCESS_EXIT_BEFORE_EXPORT=%RC%
powershell -NoProfile -ExecutionPolicy Bypass -File "%K3_ROOT%EXPORT-K3-EVIDENCE.ps1"
if errorlevel 1 (
  echo Test incomplete, failed or export failed. See export status above. Raw logs remain.
  set "RC=1"
)
>>"%K3_ROOT%k3-launcher.log" echo LAUNCHER_FINAL_EXIT=%RC%
if "%RC%"=="0" (
  echo Klart. Evidensen exporterad. Fonstret stangs automatiskt.
  exit /b 0
)
echo FEL eller ofullstandigt test. Skicka K3-evidence.zip eller den diagnostikfil som anges ovan.
echo Fonstret stannar endast vid fel.
pause
exit /b 1

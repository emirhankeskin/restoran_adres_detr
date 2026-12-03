@echo off
setlocal
cd /d "%~dp0"
set "MUSTERI_GRADLE_VERSION=8.13"
set "MUSTERI_GRADLE_HOME=%USERPROFILE%\.gradle\musteri-defteri\gradle-%MUSTERI_GRADLE_VERSION%"
if not defined JAVA_HOME if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
if not defined JAVA_HOME if exist "%LOCALAPPDATA%\Programs\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%LOCALAPPDATA%\Programs\Android Studio\jbr"
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
if not defined JAVA_HOME (
  echo Java 17 was not found. Install Android Studio with its bundled JDK or set JAVA_HOME.
  exit /b 1
)
if not exist "%MUSTERI_GRADLE_HOME%\bin\gradle.bat" (
  echo Downloading Gradle %MUSTERI_GRADLE_VERSION% from services.gradle.org...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $root=Join-Path $env:USERPROFILE '.gradle\musteri-defteri'; New-Item -ItemType Directory -Force -Path $root | Out-Null; $zip=Join-Path $root 'gradle-%MUSTERI_GRADLE_VERSION%-bin.zip'; $sum=Join-Path $root 'gradle-%MUSTERI_GRADLE_VERSION%-bin.zip.sha256'; Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-%MUSTERI_GRADLE_VERSION%-bin.zip' -OutFile $zip; Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-%MUSTERI_GRADLE_VERSION%-bin.zip.sha256' -OutFile $sum; $expected=(Get-Content -LiteralPath $sum -Raw).Trim().Split(' ')[0]; $actual=(Get-FileHash -LiteralPath $zip -Algorithm SHA256).Hash.ToLowerInvariant(); if ($actual -ne $expected.ToLowerInvariant()) { throw 'Gradle archive checksum mismatch' }; Expand-Archive -LiteralPath $zip -DestinationPath $root -Force; Remove-Item -LiteralPath $zip,$sum -Force"
  if errorlevel 1 exit /b 1
)
call "%MUSTERI_GRADLE_HOME%\bin\gradle.bat" wrapper
exit /b %ERRORLEVEL%

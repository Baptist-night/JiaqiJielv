@echo off
setlocal
cd /d "%~dp0"

REM Prefer Android Studio's bundled JDK 17 when JAVA_HOME is not configured.
if "%JAVA_HOME%"=="" (
  if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
)
if "%JAVA_HOME%"=="" (
  echo ERROR: JDK 17 not found. Install Android Studio and set JAVA_HOME to its jbr folder.
  pause
  exit /b 1
)
set "PATH=%JAVA_HOME%\bin;%PATH%"

REM Default Android SDK location; change this if your SDK is installed elsewhere.
if "%ANDROID_HOME%"=="" set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
if not exist "%ANDROID_HOME%\platforms\android-35\android.jar" (
  echo ERROR: Android SDK Platform 35 not found at "%ANDROID_HOME%".
  echo Install Android 15 / API 35 from Android Studio - Tools - SDK Manager.
  pause
  exit /b 1
)

REM Create local.properties so Gradle can locate the SDK.
> local.properties echo sdk.dir=%ANDROID_HOME:\=\\%

set "GRADLE_HOME=%USERPROFILE%\.gradle\manual-gradle-8.9"
if not exist "%GRADLE_HOME%\bin\gradle.bat" (
  echo Downloading Gradle 8.9. This is a one-time download.
  set "GRADLE_ZIP=%TEMP%\gradle-8.9-bin.zip"
  powershell -NoProfile -ExecutionPolicy Bypass -Command "Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-8.9-bin.zip' -OutFile '%TEMP%\gradle-8.9-bin.zip'; Expand-Archive -Force '%TEMP%\gradle-8.9-bin.zip' '%USERPROFILE%\.gradle\manual-gradle-8.9-temp'; Move-Item -Force '%USERPROFILE%\.gradle\manual-gradle-8.9-temp\gradle-8.9' '%USERPROFILE%\.gradle\manual-gradle-8.9'"
  if errorlevel 1 (
    echo ERROR: Gradle download failed. Check your network and try again.
    pause
    exit /b 1
  )
)
call "%GRADLE_HOME%\bin\gradle.bat" assembleDebug
if errorlevel 1 (
  echo Build failed. See the error above.
  pause
  exit /b 1
)
echo.
echo APK created at:
echo %CD%\app\build\outputs\apk\debug\app-debug.apk
pause

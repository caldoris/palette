@echo off
setlocal
set "HERE=%~dp0"
set "PALETTE_TOOLS=%HERE%.tools"
set "GRADLE_VER=7.6.4"
set "GRADLE_HOME=%PALETTE_TOOLS%\gradle-%GRADLE_VER%"
set "JDK_HOME=%PALETTE_TOOLS%\jdk17"

if defined JAVA17_HOME goto havejava
if exist "%JDK_HOME%\bin\javac.exe" set "JAVA17_HOME=%JDK_HOME%"
if defined JAVA17_HOME goto havejava
for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\jdk-17*" "%ProgramFiles%\Java\jdk-17*" "%ProgramFiles%\Microsoft\jdk-17*" "%ProgramFiles%\Amazon Corretto\jdk17*" "%ProgramFiles%\Zulu\zulu-17*" "%USERPROFILE%\.jdks\*17*" "%ProgramFiles%\Eclipse Adoptium\jdk-11*" "%USERPROFILE%\.jdks\*11.*") do if exist "%%~D\bin\javac.exe" set "JAVA17_HOME=%%~D"
if defined JAVA17_HOME goto foundjava

echo No JDK 17 found on this PC. Downloading one into the .tools folder - one time only, about 190 MB...
if not exist "%PALETTE_TOOLS%" mkdir "%PALETTE_TOOLS%"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ProgressPreference='SilentlyContinue'; $t=$env:PALETTE_TOOLS; $zip=Join-Path $t 'jdk17.zip'; $tmp=Join-Path $t 'jdk17-tmp'; Invoke-WebRequest -UseBasicParsing 'https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse' -OutFile $zip; Expand-Archive -Force -LiteralPath $zip -DestinationPath $tmp; $d=Get-ChildItem -LiteralPath $tmp | Select-Object -First 1; Move-Item -LiteralPath $d.FullName -Destination (Join-Path $t 'jdk17'); Remove-Item -Recurse -Force -LiteralPath $tmp,$zip"
if errorlevel 1 goto nojava
set "JAVA17_HOME=%JDK_HOME%"
goto havejava

:foundjava
echo Using the JDK found at %JAVA17_HOME%
:havejava
if not exist "%JAVA17_HOME%\bin\javac.exe" goto nojava

if exist "%GRADLE_HOME%\bin\gradle.bat" goto havegradle
echo Downloading Gradle %GRADLE_VER% - one time only...
if not exist "%PALETTE_TOOLS%" mkdir "%PALETTE_TOOLS%"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ProgressPreference='SilentlyContinue'; $t=$env:PALETTE_TOOLS; $zip=Join-Path $t 'gradle.zip'; Invoke-WebRequest -UseBasicParsing 'https://services.gradle.org/distributions/gradle-7.6.4-bin.zip' -OutFile $zip; Expand-Archive -Force -LiteralPath $zip -DestinationPath $t; Remove-Item -Force -LiteralPath $zip"
if errorlevel 1 goto nogradle
:havegradle
set "JAVA_HOME=%JAVA17_HOME%"
call "%GRADLE_HOME%\bin\gradle.bat" "-Dorg.gradle.java.home=%JAVA17_HOME%" %*
exit /b %errorlevel%

:nojava
echo Couldn't get a JDK 17. Install one (for example Temurin 17) and set JAVA17_HOME to its folder, then run this again.
exit /b 1
:nogradle
echo Couldn't download Gradle %GRADLE_VER%. Check your internet connection and run this again.
exit /b 1

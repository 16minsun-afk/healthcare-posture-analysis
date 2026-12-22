@echo off
rem Health Care - build (first time only) and start the program.
cd /d "%~dp0"
if not exist "target\healthcare-posture.jar" (
    echo Building the project. The first build downloads the libraries and may take a few minutes...
    call mvnw.cmd -q -DskipTests package
    if errorlevel 1 (
        echo Build failed. Install JDK 17 or later and set JAVA_HOME, then try again.
        pause
        exit /b 1
    )
)
java --enable-native-access=ALL-UNNAMED -jar "target\healthcare-posture.jar"

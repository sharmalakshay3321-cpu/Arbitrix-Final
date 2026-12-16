@echo off
cd /d "%~dp0"
if not exist lib\*.jar (
    echo Place MySQL Connector/J JAR in lib first. See README.md.
    pause
    exit /b 1
)
if not exist out mkdir out
javac --release 17 -cp "lib/*" -d out src\*.java
if errorlevel 1 exit /b 1
java -cp "out;lib/*" Main
pause

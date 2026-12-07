@echo off
cd /d "%~dp0"
if exist "target\hams-2.0.jar" (
    javaw -jar "target\hams-2.0.jar"
    exit /b 0
)
if exist "%USERPROFILE%\tools\apache-maven-3.9.9\bin\mvn.cmd" (
    call "%USERPROFILE%\tools\apache-maven-3.9.9\bin\mvn.cmd" -q package -DskipTests
    if exist "target\hams-2.0.jar" (
        javaw -jar "target\hams-2.0.jar"
        exit /b 0
    )
)
echo Could not find target\hams-2.0.jar or Maven. Run: mvn package
pause

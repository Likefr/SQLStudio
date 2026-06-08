@echo off
cd /d F:\Desktop\01-项目代码\Project\SQLStudio
F:\Desktop\01-项目代码\Project\SQLStudio\gradlew.bat --no-daemon assembleDebug
echo BUILD_EXIT_CODE=%ERRORLEVEL%

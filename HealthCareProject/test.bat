@echo off
rem Health Care - run all JUnit tests. Use "test.bat nopause" to skip the final pause.
cd /d "%~dp0"
call mvnw.cmd test
set RESULT=%ERRORLEVEL%
if /i not "%~1"=="nopause" pause
exit /b %RESULT%

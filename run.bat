@echo off
javac -d out src\triage\*.java test\Tests.java || exit /b
if "%1"=="test" (java -cp out Tests) else (java -cp out triage.App)

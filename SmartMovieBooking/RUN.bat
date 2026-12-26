@echo off
title SmartMovieBooking
color 0A
cls
echo.
echo  ============================================================
echo   SmartMovieBooking  -  Smart Movie Booking System
echo  ============================================================
echo.

set "PROJ=c:\Users\santh\OneDrive\Documents\Desktop\movies ticket booking\SmartMovieBooking"
set "JAVA_HOME=%PROJ%\jdk"
set "M2_HOME=%PROJ%\mvn"
set "PATH=%PROJ%\jdk\bin;%PROJ%\mvn\bin;%PATH%"
cd /d "%PROJ%"

echo Checking MySQL (XAMPP)...
netstat -ano 2>nul | find ":3306" >nul 2>&1
if %errorlevel% NEQ 0 (
  echo.
  echo  MySQL NOT running! Start XAMPP MySQL then press any key.
  echo.
  pause
)
echo MySQL OK on port 3306
echo.
echo  Open: http://localhost:8080
echo  Admin   : admin@smartmovie.com   / admin123
echo  Customer: customer@smartmovie.com / customer123
echo  Register: http://localhost:8080/register
echo.
echo  Press Ctrl+C to stop.
echo.

"%PROJ%\mvn\bin\mvn.cmd" spring-boot:run -f "%PROJ%\pom.xml" -Dspring.datasource.password=

pause

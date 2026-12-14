@echo off
rem Load ShittoBerry.cod onto the BlackBerry over USB.
rem Prerequisite: BlackBerry Desktop Software installed, phone connected and recognised.
set JDE=C:\Program Files\Research In Motion\BlackBerry JDE 4.2.1

if not exist ShittoBerry.cod goto nocod
if not exist "%JDE%\bin\JavaLoader.exe" goto nojde

"%JDE%\bin\JavaLoader.exe" -usb load ShittoBerry.cod
goto end

:nocod
echo ShittoBerry.cod not found: run build.bat first.
goto end
:nojde
echo JavaLoader not found in "%JDE%". Edit the JDE= line in load.bat.
:end
pause

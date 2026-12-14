@echo off
rem ShittoBerry build - Windows XP (Home or Pro, SP3), BlackBerry JDE 4.2.1 + JDK 5
rem Fallback: JDE 4.1.0 (change the JDE= line). Edit the paths if your folders differ.
set JDE=C:\Program Files\Research In Motion\BlackBerry JDE 4.2.1
set JDK=C:\Program Files\Java\jdk1.5.0_22
set PATH=%JDK%\bin;%PATH%

if not exist "%JDE%\bin\rapc.exe" goto nojde
if not exist "%JDE%\lib\net_rim_api.jar" goto nojde
if not exist "%JDK%\bin\javac.exe" goto nojdk
if not exist src\sg\Synth.java goto nosrc

"%JDE%\bin\rapc.exe" import="%JDE%\lib\net_rim_api.jar" codename=ShittoBerry ShittoBerry.rapc src\sg\Synth.java src\sg\AudioOut.java src\sg\SynthScreen.java src\sg\ShittoBerry.java
if errorlevel 1 goto fail
echo.
echo OK: ShittoBerry.cod
goto end

:nojde
echo JDE not found in "%JDE%". Edit the JDE= line in build.bat.
goto fail
:nojdk
echo JDK not found in "%JDK%". Edit the JDK= line in build.bat.
goto fail
:nosrc
echo Run build.bat from the ShittoBerry folder (src\sg must be here).
goto fail
:fail
echo.
echo BUILD FAILED
:end
pause

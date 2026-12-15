@echo off
rem ShittoBerry build - Windows XP SP3, JDK 5, BlackBerry JDE 4.1.0
rem
rem   build.bat        WAV (MMAPI) + MIDI + TONE outputs   (normal build)
rem   build.bat wav    WAV only, no Alert API (MIDI/TONE)  (test: "attempts to access a secure API")
rem   build.bat lite   MIDI + TONE only, no MMAPI reference (if the phone says "Player not found")
rem
rem The JDE must NOT be newer than the phone OS: the 8707 has 4.1.0, so use JDE 4.1.0.
rem A .cod built with JDE 4.2.1 fails on 4.1 with "Class 'javax.microedition.media.Player' not found".
set JDE=C:\Program Files\Research In Motion\BlackBerry JDE 4.1.0
set JDK=C:\Program Files\Java\jdk1.5.0_22
set PATH=%JDK%\bin;%PATH%

if not exist "%JDE%\bin\rapc.exe" goto nojde
if not exist "%JDE%\lib\net_rim_api.jar" goto nojde
if not exist "%JDK%\bin\javac.exe" goto nojdk
if not exist src\sg\Synth.java goto nosrc

set SRC=src\sg\Synth.java src\sg\Gen.java src\sg\Memory.java src\sg\Sound.java src\sg\AudioOut.java src\sg\SynthScreen.java src\sg\ShittoBerry.java
if /i "%1"=="lite" goto lite
if /i "%1"=="wav" goto wav
set SRC=%SRC% src\sg\MmapiSound.java src\sg\Tones.java src\sg\AlertSound.java
echo Build: WAV + MIDI + TONE
goto build
:wav
set SRC=%SRC% src\sg\MmapiSound.java
echo Build: WAV only (no Alert API)
goto build
:lite
set SRC=%SRC% src\sg\Tones.java src\sg\AlertSound.java
echo Build: LITE (MIDI + TONE, no MMAPI)
:build
if exist ShittoBerry.cod del ShittoBerry.cod
"%JDE%\bin\rapc.exe" import="%JDE%\lib\net_rim_api.jar" codename=ShittoBerry ShittoBerry.rapc %SRC%
if errorlevel 1 goto fail
echo.
echo OK: ShittoBerry.cod (built with "%JDE%")
goto end

:nojde
echo JDE not found in "%JDE%".
echo Install BlackBerry JDE 4.1.0 or edit the JDE= line in build.bat.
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

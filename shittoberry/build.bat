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
rem battery level in the top bar: only if DeviceInfo needs no signature (rapc writes no .csl)
set BAT=
for %%x in (cod csl cso jar jad debug log) do if exist P13_Battery.%%x del P13_Battery.%%x
"%JDE%\bin\rapc.exe" import="%JDE%\lib\net_rim_api.jar" codename=P13_Battery ShittoBerry.rapc test\sign\P13_Battery.java > P13_Battery.log 2>&1
if exist P13_Battery.cod if not exist P13_Battery.csl set BAT=src\sg\Battery.java
for %%x in (cod csl cso jar jad debug log) do if exist P13_Battery.%%x del P13_Battery.%%x
if defined BAT echo Battery: ok, shown in the top bar
if not defined BAT echo Battery: needs a signature on this JDE, top bar shows the clock only
set LIGHT=
for %%x in (cod csl cso jar jad debug log) do if exist P14_Backlight.%%x del P14_Backlight.%%x
"%JDE%\bin\rapc.exe" import="%JDE%\lib\net_rim_api.jar" codename=P14_Backlight ShittoBerry.rapc test\sign\P14_Backlight.java > P14_Backlight.log 2>&1
if exist P14_Backlight.cod if not exist P14_Backlight.csl set LIGHT=src\sg\Light.java
for %%x in (cod csl cso jar jad debug log) do if exist P14_Backlight.%%x del P14_Backlight.%%x
if defined LIGHT echo Backlight: ok, the screen stays on while the app is open
if not defined LIGHT echo Backlight: needs a signature on this JDE, the phone's own timeout applies
if exist ShittoBerry.cod del ShittoBerry.cod
"%JDE%\bin\rapc.exe" import="%JDE%\lib\net_rim_api.jar" codename=ShittoBerry ShittoBerry.rapc %SRC% %BAT% %LIGHT%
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

@echo off
rem Finds which API makes the phone say "attempts to access a secure API".
rem Builds one tiny .cod per API (test\sign\P*.java) and reports which ones need a RIM
rem signature: rapc writes a .csl file only for those. Nothing is loaded on the phone.
set JDE=C:\Program Files\Research In Motion\BlackBerry JDE 4.1.0
set JDK=C:\Program Files\Java\jdk1.5.0_22
set PATH=%JDK%\bin;%PATH%
if not exist "%JDE%\bin\rapc.exe" goto nojde
if not exist test\sign\P00_Base.java goto nosrc

echo.
echo ===== SIGNING TEST (JDE 4.1.0) =====
for %%f in (test\sign\P*.java) do call :probe %%~nf
echo ====================================
echo Send a photo of the lines above.
goto end

:probe
if exist %1.cod del %1.cod
if exist %1.csl del %1.csl
"%JDE%\bin\rapc.exe" import="%JDE%\lib\net_rim_api.jar" codename=%1 ShittoBerry.rapc test\sign\%1.java > %1.log 2>&1
if not exist %1.cod (
  echo %1  BUILD FAILED, see %1.log
  goto :eof
)
if exist %1.csl (
  echo %1  NEEDS SIGNATURE
) else (
  echo %1  ok
)
for %%x in (cod csl cso jar jad debug log) do if exist %1.%%x del %1.%%x
goto :eof

:nojde
echo JDE 4.1.0 not found in "%JDE%".
goto end
:nosrc
echo Run sign-test.bat from the ShittoBerry folder.
:end
pause

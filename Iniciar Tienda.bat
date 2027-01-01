@echo off
rem Abre la tienda. La primera vez (o si cambio el codigo) la prepara antes.
title Mi Tienda
cd /d "%~dp0"
where javac >nul 2>nul
if errorlevel 1 (
  echo.
  echo  Falta Java en esta computadora.
  echo  1. Entra a https://adoptium.net
  echo  2. Descarga e instala el JDK 17 o mas nuevo
  echo  3. Vuelve a abrir este archivo
  echo.
  pause
  exit /b 1
)
if not exist "bin\App.class" goto preparar
powershell -NoProfile -Command "$c=(Get-Item 'bin\App.class').LastWriteTime; if (Get-ChildItem src,lib -Recurse -File | Where-Object { $_.LastWriteTime -gt $c }) { exit 1 }"
if errorlevel 1 goto preparar
goto abrir

:preparar
echo.
echo  Preparando la tienda, espera un momento...
if not exist bin mkdir bin
javac -encoding UTF-8 -cp "lib/*" -d bin -sourcepath src src\App.java
if errorlevel 1 (
  echo.
  echo  No se pudo preparar. Revisa que tengas el JDK 17 o mas nuevo.
  pause
  exit /b 1
)
xcopy "src\recursos" "bin\recursos" /E /I /Y /Q >nul
copy /b "bin\App.class"+,, "bin\App.class" >nul 2>nul

:abrir
start "" javaw -cp "bin;lib/*" App

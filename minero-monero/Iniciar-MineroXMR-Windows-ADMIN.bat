@echo off
chcp 65001 >nul
title MineroXMR (administrador)
cd /d "%~dp0"

rem ============================================================================
rem  Lanzador de MineroXMR con permisos de ADMINISTRADOR.
rem  Sirve para activar las "paginas grandes" (large pages) de RandomX, que dan
rem  mas velocidad al minar Monero. Windows pedira confirmacion (aviso de UAC).
rem  Si no quieres dar permisos de administrador, usa el lanzador normal
rem  Iniciar-MineroXMR-Windows.bat: funciona igual, solo un poco mas lento.
rem ============================================================================

rem Comprueba si ya se esta ejecutando como administrador.
net session >nul 2>nul
if %errorlevel% neq 0 (
  echo.
  echo  Solicitando permisos de administrador para activar las paginas grandes...
  echo  Acepta el aviso de Windows que aparecera a continuacion.
  powershell -Command "Start-Process -FilePath '%~f0' -Verb RunAs"
  exit /b
)

cd /d "%~dp0"

rem Busca Python: primero el lanzador "py" de python.org, luego "python".
set "PY="
py -3 --version >nul 2>nul && set "PY=py -3"
if not defined PY (
  python --version >nul 2>nul && set "PY=python"
)
if not defined PY goto :nopython

%PY% -c "import sys; sys.exit(0 if sys.version_info >= (3, 9) else 1)" || goto :oldpython

echo.
echo  Iniciando MineroXMR como administrador...
echo  XMRig activara las paginas grandes para minar mas rapido.
echo  El panel se abrira en tu navegador. Puedes minimizar esta ventana.
echo  Si cierras esta ventana, la mineria se detiene.
echo.
%PY% -m monero %*
if errorlevel 1 (
  echo.
  echo  MineroXMR se cerro con un error. Revisa el mensaje de arriba.
  pause
)
exit /b

:nopython
echo.
echo  No se encontro Python en este equipo.
echo   1. Se abrira la pagina oficial de descarga de Python.
echo   2. Instala Python y MARCA la casilla "Add python.exe to PATH".
echo   3. Vuelve a abrir este archivo.
echo.
start "" "https://www.python.org/downloads/"
pause
exit /b 1

:oldpython
echo.
echo  Tu version de Python es demasiado antigua. MineroXMR necesita Python 3.9 o superior.
start "" "https://www.python.org/downloads/"
pause
exit /b 1

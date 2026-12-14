@echo off
chcp 65001 >nul
title MineroXMR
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
echo  Iniciando MineroXMR...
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

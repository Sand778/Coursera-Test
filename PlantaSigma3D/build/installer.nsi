; Instalador de PlantaSigma 3D para Windows (se compila con makensis, también desde Linux).
; Uso: makensis -DSRC=<carpeta win-unpacked> -DOUT=<archivo .exe> build/installer.nsi
Unicode true
!include "MUI2.nsh"

!define APPNAME "PlantaSigma 3D"
!define APPEXE "PlantaSigma 3D.exe"
!define VERSION "1.3.0"
!define REGKEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\PlantaSigma3D"

Name "${APPNAME} ${VERSION}"
OutFile "${OUT}"
InstallDir "$LOCALAPPDATA\Programs\PlantaSigma 3D"
InstallDirRegKey HKCU "Software\PlantaSigma3D" "InstallDir"
RequestExecutionLevel user
SetCompressor /SOLID lzma
SetCompressorDictSize 64
BrandingText "PlantaSigma 3D"
VIProductVersion "1.3.0.0"
VIAddVersionKey /LANG=1034 "ProductName" "${APPNAME}"
VIAddVersionKey /LANG=1034 "FileDescription" "Instalador de ${APPNAME}"
VIAddVersionKey /LANG=1034 "FileVersion" "${VERSION}"
VIAddVersionKey /LANG=1034 "ProductVersion" "${VERSION}"
VIAddVersionKey /LANG=1034 "LegalCopyright" "PlantaSigma 3D"

!define MUI_ICON "icon.ico"
!define MUI_UNICON "icon.ico"
!define MUI_ABORTWARNING
!define MUI_WELCOMEPAGE_TITLE "Instalación de ${APPNAME}"
!define MUI_WELCOMEPAGE_TEXT "Modelado 3D de plantas a partir de imágenes analizadas por IA, optimización Six Sigma (White a Black Belt), PCC, inventario 3D y producción de café.$\r$\n$\r$\nRecomendado: 16 GB de RAM o más y controladores de video actualizados."
!define MUI_FINISHPAGE_RUN "$INSTDIR\${APPEXE}"
!define MUI_FINISHPAGE_RUN_TEXT "Abrir ${APPNAME}"

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "Spanish"

Section "PlantaSigma 3D" SecMain
  SectionIn RO
  ; cerrar una instancia abierta antes de actualizar
  nsExec::Exec 'taskkill /F /IM "${APPEXE}"'
  SetOutPath "$INSTDIR"
  File /r "${SRC}/*"
  WriteUninstaller "$INSTDIR\Desinstalar PlantaSigma 3D.exe"
  CreateDirectory "$SMPROGRAMS\${APPNAME}"
  CreateShortcut "$SMPROGRAMS\${APPNAME}\${APPNAME}.lnk" "$INSTDIR\${APPEXE}"
  CreateShortcut "$SMPROGRAMS\${APPNAME}\Desinstalar ${APPNAME}.lnk" "$INSTDIR\Desinstalar PlantaSigma 3D.exe"
  CreateShortcut "$DESKTOP\${APPNAME}.lnk" "$INSTDIR\${APPEXE}"
  WriteRegStr HKCU "Software\PlantaSigma3D" "InstallDir" "$INSTDIR"
  WriteRegStr HKCU "${REGKEY}" "DisplayName" "${APPNAME}"
  WriteRegStr HKCU "${REGKEY}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKCU "${REGKEY}" "Publisher" "PlantaSigma 3D"
  WriteRegStr HKCU "${REGKEY}" "DisplayIcon" "$INSTDIR\${APPEXE}"
  WriteRegStr HKCU "${REGKEY}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "${REGKEY}" "UninstallString" '"$INSTDIR\Desinstalar PlantaSigma 3D.exe"'
  WriteRegDWORD HKCU "${REGKEY}" "NoModify" 1
  WriteRegDWORD HKCU "${REGKEY}" "NoRepair" 1
SectionEnd

Section "Uninstall"
  nsExec::Exec 'taskkill /F /IM "${APPEXE}"'
  RMDir /r "$INSTDIR"
  Delete "$DESKTOP\${APPNAME}.lnk"
  RMDir /r "$SMPROGRAMS\${APPNAME}"
  DeleteRegKey HKCU "${REGKEY}"
  DeleteRegKey HKCU "Software\PlantaSigma3D"
  ; Los datos del usuario (proyectos, historial) quedan en %APPDATA%\planta-sigma-3d
SectionEnd

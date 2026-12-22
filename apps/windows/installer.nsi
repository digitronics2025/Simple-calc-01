; Installer for one Windows user. It needs no administrator rights and removes
; everything it added when uninstalled. Build: see docs/systems/native-apps.md.
Unicode true
SetCompressor /SOLID lzma
ManifestDPIAware true
!include LogicLib.nsh
!include MUI2.nsh

!ifndef VERSION
  !error "Pass -DVERSION=x.y.z"
!endif
!define NAME "Simple Calc"
!define PUBLISHER "Dr. BADAWI Abdalsalam"
!define WEBSITE "https://dr-badawi-abdalsalam.com/"
!define UNINSTALL_KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\SimpleCalc"
!define DOTNET_48 528040

Name "${NAME}"
OutFile "out\SimpleCalc-Setup-${VERSION}.exe"
InstallDir "$LOCALAPPDATA\Programs\Simple Calc"
RequestExecutionLevel user
BrandingText "${PUBLISHER}"

VIProductVersion "${VERSION}.0"
VIAddVersionKey "ProductName" "${NAME}"
VIAddVersionKey "CompanyName" "${PUBLISHER}"
VIAddVersionKey "LegalCopyright" "${PUBLISHER}, ${WEBSITE}"
VIAddVersionKey "FileDescription" "${NAME} setup"
VIAddVersionKey "FileVersion" "${VERSION}"
VIAddVersionKey "ProductVersion" "${VERSION}"

!define MUI_ICON "SimpleCalc\app.ico"
!define MUI_UNICON "SimpleCalc\app.ico"
!define MUI_FINISHPAGE_RUN "$INSTDIR\SimpleCalc.exe"
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "English"

Function .onInit
  ReadRegDWORD $0 HKLM "SOFTWARE\Microsoft\NET Framework Setup\NDP\v4\Full" "Release"
  ${If} $0 < ${DOTNET_48}
    MessageBox MB_ICONSTOP "${NAME} needs Windows 11, or Windows 10 version 1903 or later." /SD IDOK
    Abort
  ${EndIf}
FunctionEnd

Section
  SetOutPath "$INSTDIR"
  File "SimpleCalc\bin\Release\net48\SimpleCalc.exe"
  WriteUninstaller "$INSTDIR\Uninstall.exe"
  CreateShortcut "$SMPROGRAMS\${NAME}.lnk" "$INSTDIR\SimpleCalc.exe"
  WriteRegStr HKCU "${UNINSTALL_KEY}" "DisplayName" "${NAME}"
  WriteRegStr HKCU "${UNINSTALL_KEY}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKCU "${UNINSTALL_KEY}" "DisplayIcon" "$INSTDIR\SimpleCalc.exe"
  WriteRegStr HKCU "${UNINSTALL_KEY}" "Publisher" "${PUBLISHER}"
  WriteRegStr HKCU "${UNINSTALL_KEY}" "URLInfoAbout" "${WEBSITE}"
  WriteRegStr HKCU "${UNINSTALL_KEY}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "${UNINSTALL_KEY}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
  WriteRegStr HKCU "${UNINSTALL_KEY}" "QuietUninstallString" '"$INSTDIR\Uninstall.exe" /S'
  WriteRegDWORD HKCU "${UNINSTALL_KEY}" "EstimatedSize" 250
  WriteRegDWORD HKCU "${UNINSTALL_KEY}" "NoModify" 1
  WriteRegDWORD HKCU "${UNINSTALL_KEY}" "NoRepair" 1
SectionEnd

Section "Uninstall"
  Delete "$SMPROGRAMS\${NAME}.lnk"
  Delete "$INSTDIR\SimpleCalc.exe"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir "$INSTDIR"
  ; The calculation history.
  Delete "$LOCALAPPDATA\Simple Calc\history.tsv"
  Delete "$LOCALAPPDATA\Simple Calc\history.tsv.new"
  RMDir "$LOCALAPPDATA\Simple Calc"
  DeleteRegKey HKCU "${UNINSTALL_KEY}"
SectionEnd

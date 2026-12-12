[Setup]
AppId={{D4D5F0C7-3F2A-4C8B-90D1-A1B2C3D40001}
AppName=AI VOICE REMOVER PRO
AppVersion=1.0.0
AppPublisher=AI VOICE REMOVER PRO
DefaultDirName={autopf}\AI VOICE REMOVER PRO
DefaultGroupName=AI VOICE REMOVER PRO
OutputDir=..\dist-installer
OutputBaseFilename=AI-VOICE-REMOVER-PRO-Setup
Compression=lzma2
SolidCompression=yes
WizardStyle=modern
ArchitecturesInstallIn64BitMode=x64
PrivilegesRequired=admin

[Files]
Source: "..\dist\AI VOICE REMOVER PRO\*"; DestDir: "{app}"; Flags: recursesubdirs ignoreversion

[Icons]
Name: "{group}\AI VOICE REMOVER PRO"; Filename: "{app}\AI VOICE REMOVER PRO.exe"
Name: "{autodesktop}\AI VOICE REMOVER PRO"; Filename: "{app}\AI VOICE REMOVER PRO.exe"; Tasks: desktopicon

[Tasks]
Name: "desktopicon"; Description: "Créer un raccourci sur le bureau"; Flags: unchecked

[Run]
Filename: "{app}\AI VOICE REMOVER PRO.exe"; Description: "Lancer AI VOICE REMOVER PRO"; Flags: postinstall nowait skipifsilent

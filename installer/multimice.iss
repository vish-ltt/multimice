#define AppName "multimice"
#define AppVersion "1.0.0"
#define FirewallRule "multimice TCP 47800"

[Setup]
AppId={{75F6C1E5-6B13-4C13-AC74-71C193A24F21}
AppName={#AppName}
AppVersion={#AppVersion}
DefaultDirName={autopf}\multimice
DefaultGroupName=multimice
OutputDir=..\dist
OutputBaseFilename=multimice-setup
PrivilegesRequired=admin
ArchitecturesInstallIn64BitMode=x64
UninstallDisplayIcon={app}\multimice.exe
Compression=lzma2
SolidCompression=yes

[Files]
Source: "..\dist\multimice.exe"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{group}\multimice"; Filename: "{app}\multimice.exe"

[Run]
Filename: "powershell.exe"; Parameters: "-NoProfile -NonInteractive -ExecutionPolicy Bypass -Command ""New-NetFirewallRule -DisplayName '{#FirewallRule}' -Direction Inbound -Action Allow -Protocol TCP -LocalPort 47800 -Program '{app}\multimice.exe' -Profile Private | Out-Null"""; Flags: runhidden; StatusMsg: "Adding the private network firewall rule..."

[UninstallRun]
Filename: "powershell.exe"; Parameters: "-NoProfile -NonInteractive -ExecutionPolicy Bypass -Command ""Get-NetFirewallRule -DisplayName '{#FirewallRule}' -ErrorAction SilentlyContinue | Remove-NetFirewallRule"""; Flags: runhidden; RunOnceId: "RemoveMultimiceFirewallRule"

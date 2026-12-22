# Run elevated from the installed app folder. Restricts the inbound rule to the private profile and TCP/47800.
$ErrorActionPreference = 'Stop'
$ruleName = 'multimice TCP 47800'
$exe = Join-Path $PSScriptRoot 'multimice.exe'
if (-not (Test-Path -LiteralPath $exe)) { throw "Missing $exe" }
New-NetFirewallRule -DisplayName $ruleName -Direction Inbound -Action Allow -Protocol TCP -LocalPort 47800 -Program $exe -Profile Private | Out-Null

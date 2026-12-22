$ErrorActionPreference = 'Stop'
Get-NetFirewallRule -DisplayName 'multimice TCP 47800' -ErrorAction SilentlyContinue | Remove-NetFirewallRule

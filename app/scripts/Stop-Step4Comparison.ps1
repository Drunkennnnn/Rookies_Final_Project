$ErrorActionPreference = 'Stop'
& (Join-Path $PSScriptRoot 'Stop-LocalTomcat.ps1')
$workspace = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$base = Join-Path $workspace '.local\step4-baseline-tomcat'
$pidFile = Join-Path $base 'process.pid'
if (Test-Path -LiteralPath $pidFile) {
    $serverProcessId = [int](Get-Content -LiteralPath $pidFile -Raw).Trim()
    $serverProcess = Get-CimInstance Win32_Process -Filter "ProcessId = $serverProcessId"
    if ($serverProcess) {
        if ($serverProcess.CommandLine -notlike "*-Dcatalina.base=$base*") { throw 'PID does not belong to the comparison baseline.' }
        [Diagnostics.Process]::GetProcessById($serverProcessId).Kill()
        Write-Output 'Stopped isolated baseline'
    }
}

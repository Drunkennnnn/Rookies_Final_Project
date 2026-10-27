$ErrorActionPreference = 'Stop'
$workspaceRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
foreach ($role in @('web', 'admin')) {
    $base = Join-Path $workspaceRoot ".local\tomcat-$role"
    $pidFile = Join-Path $base 'process.pid'
    if (-not (Test-Path -LiteralPath $pidFile)) { continue }
    $serverProcessId = [int](Get-Content -LiteralPath $pidFile -Raw).Trim()
    $serverProcess = Get-CimInstance Win32_Process -Filter "ProcessId = $serverProcessId"
    if (-not $serverProcess) { Write-Output "$role is already stopped."; continue }
    if ($serverProcess.CommandLine -notlike "*-Dcatalina.base=$base*") { throw "PID $serverProcessId does not belong to $base" }
    [Diagnostics.Process]::GetProcessById($serverProcessId).Kill()
    Write-Output "Stopped $role PID $serverProcessId"
}

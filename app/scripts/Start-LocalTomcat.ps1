param(
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$TomcatHome,
    [int]$WebPort = 0,
    [int]$AdminPort = 0,
    [switch]$PrepareOnly
)
$ErrorActionPreference = 'Stop'
if ($WebPort -ne 0 -and $WebPort -eq $AdminPort) { throw 'Use different ports for the two servers.' }
$reservedPorts = @()
try {
    if ($WebPort -eq 0) {
        $webReservation = New-Object Net.Sockets.TcpListener([Net.IPAddress]::Loopback, 0)
        $webReservation.Start(); $WebPort = $webReservation.LocalEndpoint.Port
        $reservedPorts += $webReservation
    }
    if ($AdminPort -eq 0) {
        $adminReservation = New-Object Net.Sockets.TcpListener([Net.IPAddress]::Loopback, 0)
        $adminReservation.Start(); $AdminPort = $adminReservation.LocalEndpoint.Port
        $reservedPorts += $adminReservation
    }
} finally { foreach ($reservation in $reservedPorts) { $reservation.Stop() } }
$projectRoot = Split-Path -Parent $PSScriptRoot
$workspaceRoot = Split-Path -Parent $projectRoot
if (-not $JavaHome) { throw 'Pass a Java 8 JDK with -JavaHome or JAVA_HOME.' }
if (-not $TomcatHome) {
    $TomcatHome = (Get-ChildItem -LiteralPath (Join-Path $workspaceRoot '.local\tooling\tomcat9') -Directory | Select-Object -First 1).FullName
}
if (-not (Test-Path -LiteralPath (Join-Path $TomcatHome 'bin\bootstrap.jar'))) { throw 'Tomcat 9 distribution not found.' }
$sharedUploads = Join-Path $workspaceRoot '.local\shared-uploads'
New-Item -ItemType Directory -Path $sharedUploads -Force | Out-Null
$uploadProperty = $sharedUploads + [IO.Path]::DirectorySeparatorChar
@{ webPort = $WebPort; adminPort = $AdminPort; uploads = $sharedUploads } |
    ConvertTo-Json | Set-Content -LiteralPath (Join-Path $workspaceRoot '.local\local-tomcat.json') -Encoding UTF8
foreach ($role in @('web', 'admin')) {
    $port = if ($role -eq 'web') { $WebPort } else { $AdminPort }
    $base = Join-Path $workspaceRoot ".local\tomcat-$role"
    $docBase = Join-Path $projectRoot "$role\target\$role"
    if (-not (Test-Path -LiteralPath (Join-Path $docBase 'WEB-INF\web.xml'))) { throw "Build $role.war first." }
    $existingPidFile = Join-Path $base 'process.pid'
    if (Test-Path -LiteralPath $existingPidFile) {
        $existingProcessId = [int](Get-Content -LiteralPath $existingPidFile -Raw).Trim()
        $existingProcess = Get-CimInstance Win32_Process -Filter "ProcessId = $existingProcessId"
        if ($existingProcess -and $existingProcess.CommandLine -like "*-Dcatalina.base=$base*") {
            throw "Stop the existing $role server before preparing or starting it again."
        }
    }
    New-Item -ItemType Directory -Path $base -Force | Out-Null
    if (-not (Test-Path -LiteralPath (Join-Path $base 'conf'))) {
        Copy-Item -LiteralPath (Join-Path $TomcatHome 'conf') -Destination $base -Recurse
    }
    foreach ($folder in @('logs', 'temp', 'work', 'webapps', 'conf\Catalina\localhost')) {
        New-Item -ItemType Directory -Path (Join-Path $base $folder) -Force | Out-Null
    }
    $xmlDocBase = [Security.SecurityElement]::Escape($docBase.Replace('\', '/'))
    $xmlUploads = [Security.SecurityElement]::Escape($sharedUploads.Replace('\', '/'))
    @"
<?xml version="1.0" encoding="UTF-8"?>
<Server port="-1">
  <Service name="Catalina">
    <Connector address="127.0.0.1" port="$port" protocol="HTTP/1.1" connectionTimeout="20000" />
    <Engine name="Catalina" defaultHost="localhost">
      <Host name="localhost" appBase="webapps" unpackWARs="true" autoDeploy="false" />
    </Engine>
  </Service>
</Server>
"@ | Set-Content -LiteralPath (Join-Path $base 'conf\server.xml') -Encoding UTF8
    $cookieName = $role.ToUpperInvariant() + 'JSESSIONID'
    @"
<?xml version="1.0" encoding="UTF-8"?>
<Context docBase="$xmlDocBase" sessionCookieName="$cookieName">
  <Parameter name="webBaseUrl" value="http://127.0.0.1:$WebPort" override="false" />
  <Resources><PreResources className="org.apache.catalina.webresources.DirResourceSet" base="$xmlUploads" webAppMount="/file" internalPath="/" readOnly="false" /></Resources>
</Context>
"@ | Set-Content -LiteralPath (Join-Path $base 'conf\Catalina\localhost\ROOT.xml') -Encoding UTF8
    if ($PrepareOnly) { Write-Output "Prepared $role at $base"; continue }
    $portProbe = New-Object Net.Sockets.TcpListener([Net.IPAddress]::Loopback, $port)
    try { $portProbe.Start() } catch { throw "Port $port is already in use or unavailable." } finally { $portProbe.Stop() }
    $classPath = (Join-Path $TomcatHome 'bin\bootstrap.jar') + ';' + (Join-Path $TomcatHome 'bin\tomcat-juli.jar')
    $javaArguments = @(
        "-Dcatalina.home=$TomcatHome", "-Dcatalina.base=$base",
        "-Djava.io.tmpdir=$(Join-Path $base 'temp')", "-Dstu.upload.directory=$uploadProperty",
        '-cp', $classPath, 'org.apache.catalina.startup.Bootstrap', 'start'
    )
    # Start-Process joins ArgumentList; quote every complete argument for paths with spaces.
    $quotedArguments = $javaArguments | ForEach-Object { '"' + $_.Replace('"', '\"') + '"' }
    # Use forward slashes for the trailing separator before the closing Windows quote.
    $quotedArguments[3] = '"-Dstu.upload.directory=' + $sharedUploads.Replace('\', '/') + '/"'
    $process = Start-Process -FilePath (Join-Path $JavaHome 'bin\java.exe') -ArgumentList $quotedArguments -WindowStyle Hidden -WorkingDirectory $base -RedirectStandardOutput (Join-Path $base 'stdout.log') -RedirectStandardError (Join-Path $base 'stderr.log') -PassThru
    $process.Id | Set-Content -LiteralPath (Join-Path $base 'process.pid')
    Write-Output "Started $role PID $($process.Id): http://127.0.0.1:$port"
}

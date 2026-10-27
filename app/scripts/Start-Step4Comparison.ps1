param([string]$JavaHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
$workspace = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
& (Join-Path $PSScriptRoot 'Start-LocalTomcat.ps1') -JavaHome $JavaHome
$tomcatHome = (Get-ChildItem -LiteralPath (Join-Path $workspace '.local\tooling\tomcat9') -Directory | Select-Object -First 1).FullName
$base = Join-Path $workspace '.local\step4-baseline-tomcat'
$docBase = Join-Path $workspace '.local\step4-baseline\app\target\stu'
if (-not (Test-Path -LiteralPath (Join-Path $docBase 'WEB-INF\web.xml'))) { throw 'Build isolated baseline 7b6a2ca first.' }
$pidFile = Join-Path $base 'process.pid'
if (Test-Path -LiteralPath $pidFile) {
    $priorProcessId = [int](Get-Content -LiteralPath $pidFile -Raw).Trim()
    $priorProcess = Get-CimInstance Win32_Process -Filter "ProcessId = $priorProcessId"
    if ($priorProcess -and $priorProcess.CommandLine -like "*-Dcatalina.base=$base*") { throw 'Stop existing comparison baseline first.' }
}
$listener = New-Object Net.Sockets.TcpListener([Net.IPAddress]::Loopback, 0)
$listener.Start(); $port = $listener.LocalEndpoint.Port; $listener.Stop()
New-Item -ItemType Directory -Path $base -Force | Out-Null
if (-not (Test-Path -LiteralPath (Join-Path $base 'conf'))) { Copy-Item -LiteralPath (Join-Path $tomcatHome 'conf') -Destination $base -Recurse }
foreach ($folder in @('logs','temp','work','webapps','conf\Catalina\localhost')) { New-Item -ItemType Directory -Path (Join-Path $base $folder) -Force | Out-Null }
$uploads = Join-Path $workspace '.local\step4-baseline-uploads'
New-Item -ItemType Directory -Path $uploads -Force | Out-Null
$xmlBase = [Security.SecurityElement]::Escape($docBase.Replace('\','/'))
$xmlUploads = [Security.SecurityElement]::Escape($uploads.Replace('\','/'))
@"
<?xml version="1.0" encoding="UTF-8"?>
<Server port="-1"><Service name="Catalina"><Connector address="127.0.0.1" port="$port" protocol="HTTP/1.1" /><Engine name="Catalina" defaultHost="localhost"><Host name="localhost" appBase="webapps" autoDeploy="false" /></Engine></Service></Server>
"@ | Set-Content -LiteralPath (Join-Path $base 'conf\server.xml') -Encoding UTF8
@"
<?xml version="1.0" encoding="UTF-8"?>
<Context docBase="$xmlBase" sessionCookieName="BASELINEJSESSIONID"><Resources><PreResources className="org.apache.catalina.webresources.DirResourceSet" base="$xmlUploads" webAppMount="/file" internalPath="/" readOnly="false" /></Resources></Context>
"@ | Set-Content -LiteralPath (Join-Path $base 'conf\Catalina\localhost\ROOT.xml') -Encoding UTF8
$classPath = (Join-Path $tomcatHome 'bin\bootstrap.jar') + ';' + (Join-Path $tomcatHome 'bin\tomcat-juli.jar')
$arguments = @("-Dcatalina.home=$tomcatHome","-Dcatalina.base=$base","-Djava.io.tmpdir=$(Join-Path $base 'temp')",'-cp',$classPath,'org.apache.catalina.startup.Bootstrap','start')
$quoted = $arguments | ForEach-Object { '"' + $_ + '"' }
$process = Start-Process -FilePath (Join-Path $JavaHome 'bin\java.exe') -ArgumentList $quoted -WindowStyle Hidden -WorkingDirectory $base -RedirectStandardOutput (Join-Path $base 'stdout.log') -RedirectStandardError (Join-Path $base 'stderr.log') -PassThru
$process.Id | Set-Content -LiteralPath $pidFile
$settingsPath = Join-Path $workspace '.local\local-tomcat.json'
$settings = Get-Content -LiteralPath $settingsPath -Raw -Encoding UTF8 | ConvertFrom-Json
$settings | Add-Member -NotePropertyName baselinePort -NotePropertyValue $port -Force
$settings | ConvertTo-Json | Set-Content -LiteralPath $settingsPath -Encoding UTF8
Write-Output "Started isolated baseline PID $($process.Id): http://127.0.0.1:$port"

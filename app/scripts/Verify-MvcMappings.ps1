param(
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$DependencyRepository
)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$workspaceRoot = Split-Path -Parent $projectRoot
if (-not $JavaHome) { throw 'Set JAVA_HOME to a Java 8 JDK or pass -JavaHome.' }
if (-not $DependencyRepository) { $DependencyRepository = Join-Path $workspaceRoot '.local\m2' }
$outputDirectory = Join-Path $workspaceRoot '.local\mvc-verification'
$servletApi = Join-Path $DependencyRepository 'javax\servlet\servlet-api\2.5\servlet-api-2.5.jar'
if (-not (Test-Path -LiteralPath $servletApi)) { throw "Build dependency not found: $servletApi" }
$classPath = (Join-Path $projectRoot 'target\classes') + ';' +
    (Join-Path $projectRoot 'target\stu\WEB-INF\lib\*') + ';' + $servletApi
New-Item -ItemType Directory -Path $outputDirectory -Force | Out-Null
& (Join-Path $JavaHome 'bin\javac.exe') -encoding UTF-8 -cp $classPath -d $outputDirectory (Join-Path $PSScriptRoot 'VerifyMvcMappings.java')
if ($LASTEXITCODE -ne 0) { throw 'MVC verification compilation failed.' }
$controllerTypes = Get-ChildItem -LiteralPath (Join-Path $projectRoot 'src\main\java') -Recurse -Filter '*.java' |
    Where-Object { (Get-Content -LiteralPath $_.FullName -Raw -Encoding UTF8) -match '@Controller\b' } |
    ForEach-Object {
        $sourceText = Get-Content -LiteralPath $_.FullName -Raw -Encoding UTF8
        $packageName = [regex]::Match($sourceText, 'package\s+([^;]+);').Groups[1].Value
        $packageName + '.' + $_.BaseName
    }
& (Join-Path $JavaHome 'bin\java.exe') -cp ($outputDirectory + ';' + $classPath) VerifyMvcMappings $controllerTypes
if ($LASTEXITCODE -ne 0) { throw 'MVC controller registration verification failed.' }

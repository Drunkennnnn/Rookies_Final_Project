param(
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$BuildRoot = (Split-Path -Parent $PSScriptRoot),
    [string]$DependencyRepository = (Join-Path (Split-Path -Parent $PSScriptRoot) '.local\m2')
)
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { throw 'Pass a Java 8 JDK with -JavaHome.' }
# Direct JUnit invocation for the offline cache without a Surefire JUnit provider.
# DAO/JDBC doubles only: never contacts Oracle or external services.
$classPath = @(
    (Join-Path $BuildRoot 'admin\target\test-classes'),
    (Join-Path $BuildRoot 'admin\target\classes'),
    (Join-Path $BuildRoot 'admin\target\admin\WEB-INF\lib\*'),
    (Join-Path $DependencyRepository 'javax\servlet\servlet-api\2.5\servlet-api-2.5.jar'),
    (Join-Path $DependencyRepository 'junit\junit\4.7\junit-4.7.jar')
) -join ';'
& (Join-Path $JavaHome 'bin\java.exe') -cp $classPath org.junit.runner.JUnitCore stu.admin.main.OrderProcessingTest
if ($LASTEXITCODE -ne 0) { throw 'Admin order tests failed.' }

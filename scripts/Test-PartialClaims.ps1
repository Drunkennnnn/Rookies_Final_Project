param(
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$BuildRoot = (Split-Path -Parent $PSScriptRoot),
    [string]$DependencyRepository = (Join-Path (Split-Path -Parent $PSScriptRoot) '.local\m2')
)
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { throw 'Pass a Java 8 JDK with -JavaHome.' }
# Offline service / JDBC doubles. Does not connect to Oracle or external APIs.
$classPath = @(
    (Join-Path $BuildRoot 'admin\target\test-classes'),
    (Join-Path $BuildRoot 'admin\target\classes'),
    (Join-Path $BuildRoot 'admin\target\admin\WEB-INF\lib\*'),
    (Join-Path $DependencyRepository 'javax\servlet\servlet-api\2.5\servlet-api-2.5.jar'),
    (Join-Path $DependencyRepository 'junit\junit\4.7\junit-4.7.jar')
) -join ';'
& (Join-Path $JavaHome 'bin\java.exe') -cp $classPath org.junit.runner.JUnitCore `
    stu.claims.ClaimServiceTest stu.admin.main.OrderProcessingTest stu.admin.login.AdminLoginTest
if ($LASTEXITCODE -ne 0) { throw 'Partial claim / order / authentication tests failed.' }

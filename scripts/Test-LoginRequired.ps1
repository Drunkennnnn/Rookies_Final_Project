param(
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$BuildRoot = (Split-Path -Parent $PSScriptRoot),
    [string]$DependencyRepository = (Join-Path (Split-Path -Parent $PSScriptRoot) '.local\m2')
)
$ErrorActionPreference = 'Stop'
if (-not $JavaHome) { throw 'Pass a Java 8 JDK with -JavaHome.' }
$classPath = @(
    (Join-Path $BuildRoot 'admin\target\test-classes'),
    (Join-Path $BuildRoot 'admin\target\classes'),
    (Join-Path $BuildRoot 'admin\target\admin\WEB-INF\lib\*'),
    (Join-Path $DependencyRepository 'javax\servlet\servlet-api\2.5\servlet-api-2.5.jar'),
    (Join-Path $DependencyRepository 'junit\junit\4.7\junit-4.7.jar')
) -join ';'
# Direct JUnit execution also works with the repository's offline Maven cache.
& (Join-Path $JavaHome 'bin\java.exe') "-Dlogin.test.sourceRoot=$BuildRoot" -cp $classPath org.junit.runner.JUnitCore stu.common.login.LoginRequiredTest
if ($LASTEXITCODE -ne 0) { throw 'Login-required regression tests failed.' }

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$examplesRoot = Join-Path $projectRoot 'config-examples'
foreach ($exampleFile in Get-ChildItem -LiteralPath $examplesRoot -Recurse -File) {
    $relativePath = $exampleFile.FullName.Substring($examplesRoot.Length + 1)
    $destinationPath = Join-Path $projectRoot $relativePath
    if (Test-Path -LiteralPath $destinationPath) {
        Write-Output "Kept existing local file: $relativePath"
        continue
    }
    New-Item -ItemType Directory -Path (Split-Path -Parent $destinationPath) -Force | Out-Null
    Copy-Item -LiteralPath $exampleFile.FullName -Destination $destinationPath
    Write-Output "Created local example; configure values before running: $relativePath"
}

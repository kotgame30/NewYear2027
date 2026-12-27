# PowerShell 7. Start only the prepared, closed local Magpie server. Type stop to save and exit.
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '..\..\..')).Path
$javaHome = Join-Path (Split-Path -Parent $root) 'jdk-21.0.13.1+2\bin'
$pythonHome = Join-Path $HOME '.cache\codex-runtimes\codex-primary-runtime\dependencies\python'
$previousPath = $env:PATH
$previousPython = $env:PYTHONPATH
Push-Location -LiteralPath $root
try {
    if (Test-Path -LiteralPath "$javaHome\java.exe") { $env:PATH = "$javaHome;$env:PATH" }
    if (Test-Path -LiteralPath "$pythonHome\python.exe") { $env:PATH = "$pythonHome;$env:PATH" }
    $env:PYTHONPATH = "$root\runs\py;$previousPython"
    python -B "$PSScriptRoot\qa\stage.py" verify
    if ($LASTEXITCODE -ne 0) { throw 'Local play build check failed' }
    $server = (Resolve-Path -LiteralPath 'runs\server').Path
    if ($server -ne "$root\runs\server") { throw 'Unexpected runtime path' }
    $options = ((Get-Content -Raw -LiteralPath 'runs\jvm.txt').Trim() -split '\s+')
    if ($options -match 'magpie\.(qa|transfer|gallery)|^-javaagent') { throw 'QA arguments not allowed' }
    Set-Location -LiteralPath $server
    Write-Output 'FROST WAR | 127.0.0.1:39312 | Survival | /theatre | stop'
    & java @options
    if ($LASTEXITCODE -ne 0) { throw "Server stopped with exit code $LASTEXITCODE" }
} finally {
    $env:PATH = $previousPath
    $env:PYTHONPATH = $previousPython
    Pop-Location
}

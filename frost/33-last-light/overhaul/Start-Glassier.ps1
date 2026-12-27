param(
    [string]$JavaExe,
    [switch]$PrepareOnly
)
$ErrorActionPreference = 'Stop'
$dist = Join-Path $PSScriptRoot 'Server'
$box = Join-Path $dist 'runtime-return'
if (!(Test-Path -LiteralPath (Join-Path $PSScriptRoot 'D03-build.json') -PathType Leaf)) {
    throw 'Open the isolated Glassier build folder'
}
if (!$JavaExe) {
    $javaHint = Join-Path $PSScriptRoot 'java-local.txt'
    if (Test-Path -LiteralPath $javaHint) {
        $path = (Get-Content -LiteralPath $javaHint -Raw -Encoding UTF8).Trim()
        if (Test-Path -LiteralPath $path -PathType Leaf) { $JavaExe = $path }
    }
}
$config = Join-Path $box 'server.properties'
if (Test-Path -LiteralPath $config) {
    $lines = Get-Content -LiteralPath $config
    foreach ($pair in @('server-ip=127.0.0.1','server-port=59313','online-mode=true','enforce-secure-profile=true','level-name=Frost1211')) {
        $pattern = '^\s*' + [regex]::Escape($pair.Split('=')[0]) + '\s*='
        $matchesFound = @($lines | Where-Object { $_ -match $pattern })
        if ($matchesFound.Count -ne 1 -or $matchesFound[0].Trim() -cne $pair) { throw "Expected $pair" }
    }
}
if (!$PrepareOnly) {
    $listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,59313)
    try { $listener.Start() } finally { $listener.Stop() }
    Write-Output 'Glassier D03   127.0.0.1:59313   Stop with the command stop'
}
& (Join-Path $dist 'Start-DeepWinter.ps1') -JavaExe $JavaExe -Port 59313 -Magpie -PrepareOnly:$PrepareOnly
if ($LASTEXITCODE) { exit $LASTEXITCODE }

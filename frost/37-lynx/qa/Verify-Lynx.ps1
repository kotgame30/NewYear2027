# Run inside the extracted delivery. Reads files under this folder only.
[CmdletBinding()]
param([switch]$GameOnly)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$base = [System.IO.Path]::GetFullPath($PSScriptRoot)
$prefix = $base.TrimEnd('\','/') + [System.IO.Path]::DirectorySeparatorChar
if ($GameOnly) {
    $base = Join-Path $base 'delivery'
    $list = Join-Path $base 'SHA256SUMS.txt'
} else {
    $list = Join-Path $base 'FrostWar-Lynx.sha256'
}
$seen = @{}
$count = 0
$problems = 0
foreach ($line in (Get-Content -LiteralPath $list -Encoding UTF8)) {
    if ($line -notmatch '^([a-fA-F0-9]{64})  ([^:]+)$') { throw 'Malformed checksum entry' }
    $expected = $Matches[1]
    $name = $Matches[2]
    $path = $base
    foreach ($node in $name.Split('/')) {
        if (!$node -or $node -in @('.', '..') -or $node.Contains('\')) { throw 'Invalid relative filename' }
        $path = Join-Path $path $node
        if ((Test-Path -LiteralPath $path) -and ((Get-Item -LiteralPath $path -Force).Attributes -band [IO.FileAttributes]::ReparsePoint)) {
            throw "Unexpected reparse point in $name"
        }
    }
    $full = [System.IO.Path]::GetFullPath($path)
    if (!$full.StartsWith($prefix, [System.StringComparison]::OrdinalIgnoreCase) -or $seen.ContainsKey($full)) {
        throw 'Unexpected checksum path'
    }
    $seen[$full] = $true
    $count++
    if (!(Test-Path -LiteralPath $full -PathType Leaf)) {
        Write-Warning "Missing file | $name"
        $problems++
    } elseif ((Get-FileHash -LiteralPath $full -Algorithm SHA256).Hash -ne $expected) {
        Write-Warning "Changed file | $name"
        $problems++
    }
}
if ($count -eq 0 -or ($GameOnly -and $count -ne 3)) { throw "Incomplete file list ($count)" }
if ($problems) { throw "$problems listed files are missing or changed." }
Write-Output "PASS | FROST WAR | Lynx | $count SHA-256 checks"

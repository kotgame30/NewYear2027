[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$AtlasJar,
    [Parameter(Mandatory)][string]$AntiqueAtlas,
    [Parameter(Mandatory)][string]$UnionLib,
    [Parameter(Mandatory)][string]$OutputDirectory
)
# Prepare a NEW local mods directory. No download, no launcher, no world changes.
$ErrorActionPreference = 'Stop'
$root = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($OutputDirectory)
if (Test-Path -LiteralPath $root) { throw 'Choose a new directory. Existing folders are never reused.' }
$inputs = @(
    @($AtlasJar,'Frost-Private-Antique-Atlas-0.8.0.jar','4403BD65F3E2283713E749EBE7AED6E8ACF81654A69B8EADDE76FEE129EB86A4'),
    @($AntiqueAtlas,'AntiqueAtlas-official-6849155.jar','B5B406B7B48FBDD68E66160A24145FC399F21E39F9F391120BB172E8180E45FC'),
    @($UnionLib,'UnionLib-official-6813511.jar','C17D45E053844B1A5F6FA847F2658C0476A0770D476D3FFD3808ED877F8B6A96')
)
foreach ($entry in $inputs) {
    $source = Get-Item -LiteralPath $entry[0] -Force
    if ($source.PSIsContainer -or ($source.Attributes -band [IO.FileAttributes]::ReparsePoint)) {
        throw "Expected a normal JAR file for $($entry[1])"
    }
    if ((Get-FileHash -LiteralPath $source.FullName -Algorithm SHA256).Hash -ne $entry[2]) {
        throw "Unexpected file for $($entry[1]). Check the approved build."
    }
    $entry[0] = $source.FullName
}
$directory = New-Item -ItemType Directory -Path $root
$mods = New-Item -ItemType Directory -Path (Join-Path $directory.FullName 'mods')
$lines = foreach ($entry in $inputs) {
    $target = Join-Path $mods.FullName $entry[1]
    [IO.File]::Copy($entry[0],$target,$false)
    if ((Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash -ne $entry[2]) { throw "Copy failed for $target" }
    $entry[2].ToLowerInvariant() + '  mods/' + $entry[1]
}
[IO.File]::WriteAllLines((Join-Path $directory.FullName 'SHA256SUMS.txt'),[string[]]$lines,[Text.UTF8Encoding]::new($false))
$mods.FullName

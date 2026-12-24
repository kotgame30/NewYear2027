# Copy one trusted 0.7.x client scope into an independent staging directory.
# This helper never connects to Minecraft, modifies an old profile or creates APPROVED.
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$SourceScope,
    [Parameter(Mandatory)][guid]$Holder,
    [Parameter(Mandatory)][ValidateRange(0,2147483647)][int]$BookNumber,
    [Parameter(Mandatory)][string]$OutputDirectory
)
$ErrorActionPreference = 'Stop'
$scope = Get-Item -LiteralPath $SourceScope -Force
$root = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($OutputDirectory)
if (-not $scope.PSIsContainer -or $scope.Name -cnotmatch '^w-[0-9A-Za-z_-]+$') {
    throw 'Select the innermost w-... folder of one 0.7.x client world.'
}
if ($Holder -eq [guid]::Empty) { throw 'Use the actual holder UUID in the target world.' }
if ((Test-Path -LiteralPath $root) -or $root.StartsWith(($scope.FullName + [IO.Path]::DirectorySeparatorChar),[StringComparison]::OrdinalIgnoreCase)) {
    throw 'Use a new staging folder outside the old scope.'
}
function Assert-PlainEntry([IO.FileSystemInfo]$Entry) {
    if (($Entry.Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0) { throw "Skip linked entry $($Entry.Name)" }
}
Assert-PlainEntry $scope
$names = @("atlas-$BookNumber.nbt", "terrain-$BookNumber.nbt", "route-$BookNumber.nbt", "dungeon-$BookNumber.nbt")
$files = @(foreach ($dim in Get-ChildItem -LiteralPath $scope.FullName -Directory -Force) {
    if (-not $dim.Name.StartsWith('dim-',[StringComparison]::Ordinal)) { continue }
    Assert-PlainEntry $dim
    if ($dim.Name -cnotmatch '^dim-[0-9A-Za-z_-]+$') { throw 'Unexpected dimension directory.' }
    foreach ($entry in Get-ChildItem -LiteralPath $dim.FullName -Force) {
        if ($entry.Name -cnotin $names) { continue }
        Assert-PlainEntry $entry
        if ($entry.PSIsContainer -or $entry.Length -lt 1 -or $entry.Length -gt 33554432) {
            throw "Unexpected size or entry type in $($entry.Name)."
        }
        $entry
    }
})
if ($files.Count -eq 0) { throw 'No original files match this book number.' }
New-Item -ItemType Directory -Path $root -ErrorAction Stop | Out-Null
$bundle = Join-Path $root "frost-legacy/$($Holder.ToString())/$BookNumber"
$report = foreach ($entry in $files) {
    $sub = Join-Path $bundle $entry.Directory.Name
    [IO.Directory]::CreateDirectory($sub) | Out-Null
    $dest = Join-Path $sub $entry.Name
    $hash = (Get-FileHash -LiteralPath $entry.FullName -Algorithm SHA256).Hash
    [IO.File]::Copy($entry.FullName,$dest,$false)
    if ($hash -ne (Get-FileHash -LiteralPath $dest -Algorithm SHA256).Hash) { throw 'Copy verification failed.' }
    [pscustomobject]@{Dimension=$entry.Directory.Name; File=$entry.Name; Bytes=$entry.Length; SHA256=$hash}
}
$report | Export-Csv -LiteralPath (Join-Path $root 'files.csv') -NoTypeInformation -Encoding UTF8
$report
Write-Host "Staged $($files.Count) file(s) in $bundle"
Write-Host 'No approval marker created. Check holder, scope, number and dimensions before any import.'

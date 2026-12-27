# Read-only integration check. Reads only JAR names and the 27 W11 files
# directly under mods/ and the selected game folder. Does not open a world.
[CmdletBinding()]
param(
    [Parameter(Mandatory=$true,Position=0)][string]$GameDirectory,
    [switch]$AsObject
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$root = Get-Item -LiteralPath $GameDirectory -Force
if (!$root.PSIsContainer -or $root.PSProvider.Name -ne 'FileSystem') {
    throw 'Select a local game directory containing mods.'
}
$mods = Get-Item -LiteralPath (Join-Path $root.FullName 'mods') -Force
if (!$mods.PSIsContainer -or ($mods.Attributes -band [IO.FileAttributes]::ReparsePoint)) {
    throw 'Expected a direct mods folder.'
}
$survey = Join-Path $PSScriptRoot 'evidence/proof/survey'
if (!(Test-Path -LiteralPath $survey -PathType Container)) {
    $survey = $PSScriptRoot
}
function Read-LynxFiles([string]$Edition) {
    $file = Join-Path $survey "$Edition/hashes.json"
    $set = Get-Content -LiteralPath $file -Encoding UTF8 -Raw | ConvertFrom-Json
    $names = @{}
    foreach ($row in $set.PSObject.Properties) {
        if ($row.Name -notmatch '^(mods/[a-zA-Z0-9+_. ()-]+\.jar|hooks\.csv|north\.csv|mobspots\.csv)$') { continue }
        if ($row.Value -notmatch '^[a-f0-9]{64}$') { throw 'Malformed reference' }
        $names.Add($row.Name, $row.Value)
    }
    if ($names.Count -ne 27) { throw 'Missing reference files' }
    return $names
}
$old = Read-LynxFiles 'before'
$new = Read-LynxFiles 'after'
$setOfFour = @('mods/BlueTrace.jar','mods/FrostNorth.jar','mods/FrostLynxLab.jar','mods/FrostLynx.jar')
$rows = foreach ($name in ($old.Keys | Sort-Object)) {
    if (!$new.ContainsKey($name) -or (($old[$name] -ne $new[$name]) -ne ($name -in $setOfFour))) {
        throw 'Unexpected changes in the reference'
    }
    $path = Join-Path $root.FullName $name
    $hash = ''
    if (!(Test-Path -LiteralPath $path -PathType Leaf)) {
        $status = 'MISSING'
    } elseif ((Get-Item -LiteralPath $path -Force).Attributes -band [IO.FileAttributes]::ReparsePoint) {
        $status = 'LINK'
    } else {
        $hash = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash.ToLowerInvariant()
        $status = if ($hash -eq $old[$name]) {
            if ($name -in $setOfFour) { 'W11' } else { 'SAME' }
        } elseif ($hash -eq $new[$name]) { 'LYNX' } else { 'OTHER' }
    }
    [pscustomobject]@{File=$name; State=$status; Actual=$hash; W11=$old[$name]; Revision=$new[$name]}
}
$members = @($rows | Where-Object { $_.File -in $setOfFour })
$extras = @(Get-ChildItem -LiteralPath $mods.FullName -File -Filter '*.jar' | Where-Object {
    !$old.ContainsKey('mods/' + $_.Name)
})
$changed = @($rows | Where-Object { $_.State -in @('OTHER','MISSING','LINK') })
$edition = if (@($members | Where-Object State -eq 'W11').Count -eq 4) {
    'W11'
} elseif (@($members | Where-Object State -eq 'LYNX').Count -eq 4) {
    'LYNX'
} else { 'REVIEW' }
if ($AsObject) {
    [pscustomobject]@{Edition=$edition; Differences=$changed.Count; Extras=$extras.Count; Files=$rows}
} else {
    $rows | Where-Object { $_.State -ne 'SAME' } | Select-Object File,State | Format-Table -AutoSize
    Write-Output ("LYNX set | {0} | Other or missing files {1} | Extra JAR files {2}" -f $edition,$changed.Count,$extras.Count)
    if ($edition -eq 'REVIEW' -or $changed.Count -or $extras.Count) {
        Write-Output 'Compare the affected sources before integration. No files have been changed.'
    } else {
        Write-Output 'The 24 listed modules and three route files match this edition. World data has not been checked.'
    }
}

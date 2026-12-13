param(
    [string]$Downloads = (Join-Path $env:USERPROFILE 'Downloads'),
    [string]$GameDir = (Join-Path $env:LOCALAPPDATA 'FrostWar\Guest-21.8.57')
)
$ErrorActionPreference='Stop'
$files=@(Get-Content -LiteralPath "$PSScriptRoot/SHA256SUMS.txt")
if($files.Count -ne 3){throw 'Expected three pinned dependencies'}
foreach($line in $files){
    if($line -cnotmatch '^([0-9A-F]{64})  ([a-z0-9.-]+\.jar)$'){throw 'Invalid manifest'}
    $file=Join-Path $Downloads $Matches[2]
    if((Get-FileHash -LiteralPath $file).Hash -ne $Matches[1]){throw "Wrong SHA256: $file"}
}
$target=[IO.Path]::GetFullPath($GameDir)
if(Test-Path -LiteralPath $target){throw "Choose a new game directory. Already exists: $target"}
$parent=[IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($target))
$temp=New-Item -ItemType Directory -Path (Join-Path $parent.FullName ([guid]::NewGuid().ToString('N')))
$mods=New-Item -ItemType Directory -Path (Join-Path $temp.FullName 'mods')
foreach($line in $files){
    $hash,$name=$line -split '  ',2
    if($name -like '*-installer.jar'){continue}
    Copy-Item -LiteralPath (Join-Path $Downloads $name) -Destination $mods.FullName
    if((Get-FileHash -LiteralPath (Join-Path $mods.FullName $name)).Hash -ne $hash){throw 'Copy verification failed'}
}
if(@(Get-ChildItem -LiteralPath $mods.FullName).Count -ne 2){throw 'Expected two mods'}
Copy-Item -LiteralPath "$PSScriptRoot/options.txt" -Destination $temp.FullName
[IO.Directory]::Move($temp.FullName,$target)
Write-Output "Minecraft Java 1.21.8 / NeoForge 21.8.57 / Java 21"
Write-Output "Game directory: $target"

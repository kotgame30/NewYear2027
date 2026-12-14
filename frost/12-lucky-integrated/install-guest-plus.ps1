param(
    [string]$BaseProfile=(Join-Path $env:LOCALAPPDATA 'FrostWar\Guest-21.8.57'),
    [string]$GameDir=(Join-Path $env:LOCALAPPDATA 'FrostWar\Guest-Plus-0.7.0'),
    [string]$VendorDirectory="$PSScriptRoot/vendor-local",
    [switch]$FetchDependencies
)
$ErrorActionPreference='Stop'
$target=[IO.Path]::GetFullPath($GameDir)
if (Test-Path -LiteralPath $target){throw 'Choose a new game directory'}
$pins=@{
    'lucky-block-neoforge-1.21.6-13.0.jar'='E4C8A2750B2084B511D0DF9105267727926FC8206094D3F5BA7D5F8B21ACC3C6'
    'kotlinforforge-5.12.0-all.jar'='095AED94F21B4E55895B21EA957750AE3AB829FBCFC6D3C66A3489F5F1128D46'
}
foreach($name in $pins.Keys){
    if((Get-FileHash -LiteralPath "$BaseProfile/mods/$name").Hash -ne $pins[$name]){throw "Check FW-05: $name"}
}
if ($FetchDependencies){New-Item -ItemType Directory -Force $VendorDirectory | Out-Null}
$extra=& "$PSScriptRoot/gunsmod.ps1" -Directory $VendorDirectory -Fetch:$FetchDependencies
$parent=[IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($target))
$temp=New-Item -ItemType Directory -Path (Join-Path $parent.FullName ([guid]::NewGuid().ToString('N')))
$mods=New-Item -ItemType Directory -Path (Join-Path $temp.FullName 'mods')
foreach($name in $pins.Keys){
    Copy-Item -LiteralPath "$BaseProfile/mods/$name" -Destination $mods.FullName
}
Copy-Item -LiteralPath $extra -Destination $mods.FullName
if (Test-Path -LiteralPath "$BaseProfile/options.txt"){
    Copy-Item -LiteralPath "$BaseProfile/options.txt" -Destination $temp.FullName
}
[IO.Directory]::Move($temp.FullName,$target)
Write-Output "Guest Plus directory: $target"

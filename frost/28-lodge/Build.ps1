param(
 [Parameter(Mandatory)][string]$JdkDirectory,
 [Parameter(Mandatory)][string]$ClientDirectory,
 [Parameter(Mandatory)][string]$Runtime,
 [Parameter(Mandatory)][string]$OutputDirectory
)
$ErrorActionPreference='Stop'
$root=(Resolve-Path $Runtime).Path
if(Test-Path -LiteralPath $OutputDirectory){throw 'Use a new empty output path'}
$dest=(New-Item -ItemType Directory -Path $OutputDirectory).FullName
$spec=@{
  Edition='0.9.3-trust.1'
  JdkDirectory=$JdkDirectory
  ClientDirectory=$ClientDirectory
  LibrariesDirectory="$root/libraries"
  GeckoLibJar="$root/mods/geckolib-neoforge-1.21.1-4.9.6.jar"
  SableBackpackJar="$root/mods/travelersbackpack-neoforge-1.21.1-10.1.41.jar"
  OutputDirectory=$dest
  WithBlueWatch=$true
  WithLodge=$true
  CheckRules=$true
}
& "$PSScriptRoot/../19-beaver-mine/Build-Beaver.ps1" @spec
if($LASTEXITCODE){throw 'Local build failed'}
Get-FileHash -LiteralPath "$dest/LuckyGroundwork.jar"

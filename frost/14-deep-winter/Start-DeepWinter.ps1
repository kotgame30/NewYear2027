
param(
 [string]$JavaExe,
 [switch]$PrepareOnly,
 [switch]$AcceptEula,
 [ValidateRange(1,65535)][int]$Port=59121
)
$ErrorActionPreference='Stop'
$root=$PSScriptRoot
$runtime=Join-Path $root 'runtime'
$marker=Join-Path $runtime 'frost-1211.marker'
if(Test-Path -LiteralPath $runtime){
 if(!(Test-Path -LiteralPath $marker)){throw 'Use a separate, empty Deep Winter folder.'}
}else{
 if(!(Test-Path -LiteralPath $runtime)){[void](New-Item -ItemType Directory -Path $runtime)}
 Set-Content -LiteralPath $marker -Encoding ASCII -Value 'Frost1211'
}
if(!(Test-Path -LiteralPath "$root/Frost1211.zip") -or !(Test-Path -LiteralPath "$root/world.sha256")){throw 'Use the extracted Server Setup archive from the release.'}
if((Get-FileHash -LiteralPath "$root/Frost1211.zip" -Algorithm SHA256).Hash -ne (Get-Content -LiteralPath "$root/world.sha256" -First 1).Trim()){throw 'Deep Winter map checksum mismatch'}
$modDir=Join-Path $runtime 'mods'
[void](New-Item -ItemType Directory -Path $modDir -Force)
$mods=Get-Content -LiteralPath "$root/mods.lock.json" -Raw | ConvertFrom-Json
foreach($mod in $mods){
 if($mod.file -notmatch '^[a-zA-Z0-9._+-]+\.jar$' -or ([Uri]$mod.url).Host -ne 'cdn.modrinth.com'){throw 'Invalid mod lock entry'}
 $dest=Join-Path $modDir $mod.file
 if(!(Test-Path -LiteralPath $dest)){
   Invoke-WebRequest -UseBasicParsing -Uri $mod.url -OutFile "$dest.part"
   if((Get-FileHash -LiteralPath "$dest.part" -Algorithm SHA512).Hash -ne $mod.sha512){throw "Checksum mismatch: $($mod.file)"}
   Move-Item -LiteralPath "$dest.part" -Destination $dest
 } elseif((Get-FileHash -LiteralPath $dest -Algorithm SHA512).Hash -ne $mod.sha512){throw "Checksum mismatch: $($mod.file)"}
}
$allow=@($mods.file)+'LuckyGroundwork.jar'
if(Get-ChildItem -LiteralPath $modDir -Filter '*.jar' | Where-Object Name -NotIn $allow){throw 'Unexpected mod in the dedicated Deep Winter runtime'}
$configDir=Join-Path $runtime 'config'; [void](New-Item -ItemType Directory -Path $configDir -Force)
Get-ChildItem -LiteralPath "$root/config-defaults" -Recurse -File | ForEach-Object {
 $tail=$_.FullName.Substring((Resolve-Path "$root/config-defaults").Path.Length+1)
 $dest=Join-Path $configDir $tail
 if(!(Test-Path -LiteralPath $dest)){[void](New-Item -ItemType Directory -Path (Split-Path $dest) -Force);Copy-Item -LiteralPath $_.FullName -Destination $dest}
}
& "$root/server.ps1" -JavaExe $JavaExe -Port $Port -PrepareOnly:$PrepareOnly -AcceptEula:$AcceptEula

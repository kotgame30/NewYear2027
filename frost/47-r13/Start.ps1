$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$java=if($env:JAVA_21_HOME){Join-Path $env:JAVA_21_HOME 'bin/java.exe'}else{(Get-Command java.exe).Source}
if(((& $java -version 2>&1) -join ' ') -notmatch 'version "21[."]'){throw 'Java 21 required'}
if(!(Test-Path eula.txt) -or !(Select-String -Quiet -Path eula.txt -Pattern '^eula=true$')){
 Write-Host 'Read https://aka.ms/MinecraftEULA'
 if((Read-Host 'Type YES to accept the Minecraft EULA') -cne 'YES'){exit 1}
 'eula=true'|Set-Content eula.txt -Encoding ascii
}
foreach($entry in (Get-Content mods.lock.json -Raw|ConvertFrom-Json)){
 if($entry.path -notmatch '^mods/[a-zA-Z0-9._+-]+\.jar$' -or ([uri]$entry.url).Host -notin @('cdn.modrinth.com','edge.forgecdn.net')){throw 'Invalid entry'}
 $file=$entry.path
 if(!(Test-Path $file)){
  Invoke-WebRequest $entry.url -OutFile "$file.part"
  if((Get-FileHash "$file.part" -Algorithm SHA512).Hash -ne $entry.sha512){throw "Checksum mismatch $file"}
  Move-Item "$file.part" $file
 }
 if((Get-FileHash $file -Algorithm SHA512).Hash -ne $entry.sha512){throw "Wrong version $file"}
}
$argfile='libraries/net/neoforged/neoforge/21.1.268/win_args.txt'
if(!(Test-Path $argfile)){
 $jar='neoforge-21.1.268-installer.jar'
 if(!(Test-Path $jar)){Invoke-WebRequest "https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.268/$jar" -OutFile $jar}
 if((Get-FileHash $jar).Hash -ne '6E9DA1F350AB34B303EBDEC2D446389BD176632D84B61F7BA52EB5A80086C8FF'){throw 'Installer checksum mismatch'}
 & $java -jar $jar --installServer
 if($LASTEXITCODE -or !(Test-Path $argfile)){throw 'NeoForge installation failed'}
}
& $java -Xms1G -Xmx5G '-Dfrost.lodge=false' '-Dfrost.magpie=true' '-Dfrost.snowTheatre=true' '-Dfrost.fjord=true' '-Dfrost.greenMerchant=true' '-Dfrost.banya=true' '-Dfrost.crowTower=true' '-Dfrost.walrus=true' '-Dfrost.beaver=true' '-Dfrost.market.place=true' '-Dfrost.expand5500=true' '-Dfile.encoding=UTF-8' "@$argfile" nogui
exit $LASTEXITCODE

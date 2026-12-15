param(
    [string]$JavaExe,
    [switch]$PrepareOnly,
    [switch]$AcceptEula,
    [int]$Port=25565
)
$ErrorActionPreference='Stop'
$root=$PSScriptRoot
$runtime=Join-Path $root 'runtime'
$version='21.1.268'
if($Port -lt 1 -or $Port -gt 65535){throw 'Invalid port'}
if (!$JavaExe){
    $candidates=@("$env:JAVA_21_HOME/bin/java.exe","$env:JAVA_HOME/bin/java.exe")
    $candidates+=@(Get-ChildItem "$root/jdk-21*/bin/java.exe","$env:ProgramFiles/Eclipse Adoptium/jdk-21*/bin/java.exe","$env:ProgramFiles/Java/jdk-21*/bin/java.exe" -ErrorAction SilentlyContinue|ForEach-Object FullName)
    $candidates+=@(Get-Command java.exe -ErrorAction SilentlyContinue|ForEach-Object Source)
    $JavaExe=$candidates|Where-Object {Test-Path -LiteralPath $_ -PathType Leaf}|Select-Object -First 1
}
if(!$JavaExe){throw 'Java 21 x64 required. Set JAVA_21_HOME or pass -JavaExe.'}
$java=(Resolve-Path -LiteralPath $JavaExe).Path
$info=[Diagnostics.ProcessStartInfo]::new($java,'-version')
$info.UseShellExecute=$false
$info.RedirectStandardError=$true
$info.CreateNoWindow=$true
$check=[Diagnostics.Process]::Start($info)
$details=$check.StandardError.ReadToEnd()
$check.WaitForExit()
if($details -notmatch 'version "21[."]' -or $details -notmatch '64-Bit'){throw "Java 21 x64 required. Found $java"}
function Assert-FrostDigest([string]$Path,[string]$Hash){
    if((Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash -ne $Hash){throw "Checksum mismatch: $Path"}
}
$jarHash=((Get-Content "$root/SHA256SUMS.txt" -First 1) -split ' ')[0]
Assert-FrostDigest "$root/LuckyGroundwork.jar" $jarHash
if(!(Test-Path -LiteralPath $runtime)){
    New-Item -ItemType Directory $runtime|Out-Null
    Set-Content "$runtime/frost-1211.marker" 'Frost1211' -Encoding ASCII
}
if(!(Test-Path "$runtime/frost-1211.marker")){throw 'Use a separate, empty directory for this server.'}
if(!(Test-Path "$runtime/eula.txt") -or !(Select-String '^eula=true$' "$runtime/eula.txt" -Quiet)){
    if(!$AcceptEula){
        Write-Host 'Read the Minecraft EULA at https://aka.ms/MinecraftEULA'
        if((Read-Host 'Type YES to accept and run this server') -cne 'YES'){throw 'EULA not accepted'}
    }
    Set-Content "$runtime/eula.txt" 'eula=true' -Encoding ASCII
}
Push-Location -LiteralPath $runtime
try{
    $argsPath="libraries/net/neoforged/neoforge/$version/win_args.txt"
    if(!(Test-Path $argsPath)){
        $installer="neoforge-$version-installer.jar"
        if(!(Test-Path $installer)){
            $url="https://maven.neoforged.net/releases/net/neoforged/neoforge/$version/$installer"
            Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile "$installer.part"
            Move-Item -LiteralPath "$installer.part" -Destination $installer
        }
        Assert-FrostDigest $installer '6E9DA1F350AB34B303EBDEC2D446389BD176632D84B61F7BA52EB5A80086C8FF'
        & $java -jar $installer --installServer
        if($LASTEXITCODE -or !(Test-Path $argsPath)){throw 'NeoForge installation failed'}
    }
    New-Item -ItemType Directory -Force mods|Out-Null
    if(!(Test-Path mods/LuckyGroundwork.jar)){Copy-Item "$root/LuckyGroundwork.jar" mods}
    Assert-FrostDigest 'mods/LuckyGroundwork.jar' $jarHash
    if(!(Test-Path server.properties)){
        Set-Content server.properties -Encoding ASCII -Value @"
level-name=Frost1211
level-seed=20270101
server-ip=127.0.0.1
server-port=$Port
online-mode=true
enforce-secure-profile=true
enable-query=false
enable-rcon=false
gamemode=survival
difficulty=normal
pvp=true
max-players=12
spawn-protection=0
view-distance=6
simulation-distance=5
"@
    }
    if(!(Select-String '^level-name=Frost1211$' server.properties -Quiet)){throw 'Expected the isolated Frost1211 world'}
    if(!(Test-Path Frost1211)){
        if(Test-Path "$root/Frost1211.zip"){
            $hash=(Get-Content "$root/world.sha256" -First 1).Trim()
            Assert-FrostDigest "$root/Frost1211.zip" $hash
            Expand-Archive -LiteralPath "$root/Frost1211.zip" -DestinationPath $runtime
        }else{
            & node "$root/prepare.cjs" $java
            if($LASTEXITCODE){throw 'World generation failed. Keep the failed copy for inspection.'}
        }
    }
    if(!(Test-Path Frost1211/level.dat) -or !(Test-Path Frost1211/lucky-sites.tsv) -or
       (Get-Content Frost1211/lucky-sites.tsv).Count -ne 289){throw 'Incomplete world. Expected 288 Lucky Blocks.'}
    Write-Output "FROST 1.21.1 ready in $runtime"
    if(!$PrepareOnly){
        & $java -Xms512m -Xmx4g -XX:ActiveProcessorCount=6 '-Dfile.encoding=UTF-8' '-Dfrost.greenMerchant=true' '-Dfrost.banya=true' '-Dfrost.crowTower=true' "@$argsPath" nogui
        if($LASTEXITCODE){throw 'Server stopped with an error'}
    }
}finally{Pop-Location}

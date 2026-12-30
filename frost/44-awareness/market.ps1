param([string]$Root="E:/NewYear2027")
$ErrorActionPreference="Stop"
$lab="$Root/EyeLab"
$orig="$lab/market-base/FrostMarket.jar"
New-Item -ItemType Directory -Force "$lab/market-base","$lab/market-classes"|Out-Null
if(!(Test-Path $orig)){Copy-Item "$Root/TracksLab/client/mods/FrostMarket.jar" $orig}
if((Get-FileHash $orig).Hash -ne "F077B08E24E1544730A3455AB4175FD9FDEADDEBCF9A79534090F89C5C8B0212"){throw "Wrong market base"}
$cp=(Get-Content "$Root/CombatLab/test/classpath.txt" -Raw).Trim().Replace('-cp "','-cp "'+$orig+';')
$cp|Set-Content "$lab/market.cp" -Encoding utf8
& javac -proc:none --release 21 -encoding UTF-8 "@$lab/market.cp" -d "$lab/market-classes" "$PSScriptRoot/../37-market/src/fw/market/Cash.java"
if($LASTEXITCODE){throw "compile"}
Copy-Item $orig "$lab/FrostMarket.jar" -Force
& jar uf "$lab/FrostMarket.jar" -C "$lab/market-classes" fw/market/Cash.class
if($LASTEXITCODE){throw "jar"}

param([string]$Lab="$PSScriptRoot/../../../EyeLab/Points",[string]$Mods="$PSScriptRoot/../../../TracksLab/client/mods",[string]$Base="$Lab/base/FrostNorthernAtlas.jar",[string]$GameClasspath="$PSScriptRoot/../../../CombatLab/test/classpath.txt",
      [string]$Libraries="$PSScriptRoot/../../../TracksLab/server/libraries",[string]$Python="python")
$ErrorActionPreference="Stop"
if((Get-FileHash $Base).Hash -ne 'A9079EE2D5755333CF950911A42AB6220F4E9583DE80F355570530A81E0D245F'){throw 'Expected original test Atlas JAR'}
New-Item -ItemType Directory -Force "$Lab/patch"|Out-Null
& "$PSScriptRoot/../43-snowtracks/build.ps1" -Lab "$Lab/tracks" -Classpath $GameClasspath
Copy-Item -LiteralPath "$Lab/tracks/FrostTracks-1.0.0.jar" -Destination "$Lab/FrostTracks-1.0.0.jar" -Force
$cp=(Get-Content -LiteralPath $GameClasspath -Raw).Replace('-cp "',('-cp "'+(Resolve-Path $Base).Path+';'+(Resolve-Path "$Mods/LuckyGroundwork.jar").Path+';')).Replace('\','/')
if(!$cp.Contains('-cp "')){throw 'GameClasspath must be a javac argument file with a quoted -cp path'}
$cp|Set-Content "$Lab/compile.cp" -Encoding utf8
$north="$PSScriptRoot/../21-wide-atlas/atlas/src"
$parts=@('SkillData','Skill','SkillEffects','SkillAnvilMixin','SurvivalSkills','DefenseSkills','FirearmSkills','ArcherySkills') | ForEach-Object {"$north/$_.java"}
javac -proc:none --release 21 -encoding UTF-8 "@$Lab/compile.cp" -d "$Lab/patch" "$PSScriptRoot/atlas-patch/AtlasPoints.java" @parts
if($LASTEXITCODE){throw 'Atlas'}
& $Python -B "$PSScriptRoot/journeys/chronicles.py" $Lab "$Mods/FrostTrials.jar"
if($LASTEXITCODE){throw 'Personal achievements'}
Copy-Item $Base "$Lab/FrostNorthernAtlas.jar" -Force
jar uf "$Lab/FrostNorthernAtlas.jar" -C "$Lab/patch" northatlas
if($LASTEXITCODE){throw 'Atlas packaging'}
# Install the current TaCZ profile into the lab build only. The client/server do not require Python.
$outAtlas = Join-Path $Lab ("arsenal-" + [guid]::NewGuid().ToString("N") + ".jar")
& $Python -B "$PSScriptRoot/../45-firearms/build.py" "$Lab/FrostNorthernAtlas.jar" $Mods $Libraries $outAtlas
if($LASTEXITCODE){throw 'TaCZ R8'}
Move-Item -LiteralPath $outAtlas -Destination "$Lab/FrostNorthernAtlas.jar" -Force
$cp.Replace('-cp "',('-cp "'+(Resolve-Path "$Lab/patch").Path+';'+(Resolve-Path "$Lab/FrostTracks-1.0.0.jar").Path+';')).Replace('\','/')|Set-Content "$Lab/eye.cp" -Encoding utf8
& "$PSScriptRoot/build.ps1" -Lab $Lab -Classpath "$Lab/eye.cp"

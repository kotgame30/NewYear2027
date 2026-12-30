param([string]$Lab="$PSScriptRoot/../../../TracksLab",[string]$Classpath="$PSScriptRoot/../../../CombatLab/test/classpath.txt")
$ErrorActionPreference="Stop"
$classes="$Lab/classes"
New-Item -ItemType Directory -Force "$classes/META-INF","$classes/assets/frosttracks/textures"|Out-Null
& javac -proc:none --release 21 -encoding UTF-8 "@$Classpath" -d $classes (Get-ChildItem "$PSScriptRoot/src/fw/tracks/*.java").FullName
if($LASTEXITCODE){throw "compile"}
'modLoader="javafml"
loaderVersion="[4,)"
license="All Rights Reserved"
[[mods]]
modId="frosttracks"
version="1.1.0"
displayName="Frost War · Snow Tracks"' | Set-Content "$classes/META-INF/neoforge.mods.toml" -Encoding utf8
Add-Type -AssemblyName System.Drawing
$img=[Drawing.Bitmap]::new(16,8)
$lines='...........###..','.####...##a###a.','.#aa#..a##a###a#','.#aa#..a##a###a#','.#aa#..a##a###a#','.#aa#..a##a###a#','.####...###a###.','..+++....+++++..'
$colors=@{'#'='6987ab';'a'='91b0cd';'+'='e8faff'}
for($y=0;$y -lt 8;$y++){for($x=0;$x -lt 16;$x++){$k=[string]$lines[$y][$x];if($colors[$k]){$img.SetPixel($x,$y,[Drawing.ColorTranslator]::FromHtml('#'+$colors[$k]))}}}
$img.Save([IO.Path]::GetFullPath("$classes/assets/frosttracks/textures/sole.png"),[Drawing.Imaging.ImageFormat]::Png);$img.Dispose()
& jar --create --file "$Lab/FrostTracks-1.0.0.jar" -C $classes .
if($LASTEXITCODE){throw "jar"}

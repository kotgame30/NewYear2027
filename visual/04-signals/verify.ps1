$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Drawing
function Assert-Pack($ok,$why){ if(!$ok){ throw $why } }
$work=(New-Item -ItemType Directory "$PSScriptRoot/../../build/check-$([guid]::NewGuid().ToString('N'))").FullName
$zip=[IO.Compression.ZipFile]::OpenRead("$PSScriptRoot/WinterSignals.zip")
try{
 $names=@($zip.Entries|Where-Object Name|ForEach-Object FullName)
 Assert-Pack ($names.Count -eq 20 -and ($names|Sort-Object -Unique).Count -eq 20) "Duplicate/unexpected entry count $($names.Count)"
 foreach($n in $names){Assert-Pack ($n -cmatch '^(pack\.mcmeta|assets/[a-z0-9_./]+)$' -and !$n.Contains('..')) $n}
}finally{$zip.Dispose()}
[IO.Compression.ZipFile]::ExtractToDirectory("$PSScriptRoot/WinterSignals.zip","$work/pack")
[IO.Compression.ZipFile]::ExtractToDirectory("$PSScriptRoot/../../release/0.23.0-rc/NewYear2027-Voice-1.21.11.zip","$work/voice")
[IO.Compression.ZipFile]::ExtractToDirectory("$PSScriptRoot/../03-city/WinterIcons.zip","$work/icons")
$p="$work/pack"
$m=(Get-Content "$p/pack.mcmeta" -Raw|ConvertFrom-Json).pack
Assert-Pack (($m.min_format -join '.') -eq '75.0' -and ($m.max_format -join '.') -eq '75.0') 'format'
'PASS 20 distinct files, root metadata, resource format 75.0'
foreach($id in 'snowball','amethyst_shard','magma_cream'){
 $selector=(Get-Content "$p/assets/minecraft/items/$id.json" -Raw|ConvertFrom-Json).model
 Assert-Pack ($selector.type -eq 'minecraft:select' -and $selector.property -eq 'minecraft:custom_model_data' -and $selector.index -eq 0 -and $selector.cases.Count -eq 1 -and $selector.cases[0].when -eq 'winter_demo' -and $selector.cases[0].model.model -eq "winter:item/$id" -and $selector.fallback.model -eq "minecraft:item/$id") $id
 $model=Get-Content "$p/assets/winter/models/item/$id.json" -Raw|ConvertFrom-Json
 Assert-Pack ($model.parent -eq 'minecraft:item/generated' -and $model.textures.layer0 -eq "winter:item/$id") $id
 $png="assets/winter/textures/item/$id.png"
 $img=[Drawing.Bitmap]::new("$p/$png")
 try{Assert-Pack ($img.Width -eq 16 -and $img.Height -eq 16 -and $img.GetPixel(0,0).A -eq 0) $id}finally{$img.Dispose()}
 Assert-Pack ((Get-FileHash "$p/$png").Hash -eq (Get-FileHash "$work/icons/$png").Hash) $png
 "PASS $id original RGBA 16x16, winter_demo and vanilla fallback"
}
$ns='assets/newyeargate'
$defs=Get-Content "$p/$ns/sounds.json" -Raw|ConvertFrom-Json -AsHashtable
Assert-Pack ($defs.Count -eq 7) 'sound count'
foreach($key in 'voice.gate','voice.raid','voice.finale','cue.ok','cue.dark','cue.lit','cue.end'){
 $file=$key.Replace('.','/')
 $ogg="$ns/sounds/$file.ogg"
 Assert-Pack ($defs[$key].sounds.Count -eq 1 -and $defs[$key].sounds[0].name -eq "newyeargate:$file" -and $defs[$key].subtitle -eq "newyeargate.$key") $key
 foreach($loc in 'ru_ru','en_us'){
  $lang=Get-Content "$p/$ns/lang/$loc.json" -Raw|ConvertFrom-Json -AsHashtable
  Assert-Pack ($lang["newyeargate.$key"].Length -gt 0) $loc
 }
 $b=[IO.File]::ReadAllBytes("$p/$ogg")
 Assert-Pack ([Text.Encoding]::ASCII.GetString($b,0,4) -eq 'OggS' -and [Text.Encoding]::ASCII.GetString($b,29,6) -eq 'vorbis' -and $b[39] -eq 1 -and [BitConverter]::ToInt32($b,40) -eq 44100) $ogg
 if($key.StartsWith('voice.')){Assert-Pack ((Get-FileHash "$p/$ogg").Hash -eq (Get-FileHash "$work/voice/$ogg").Hash) $ogg}
 "PASS $key one Ogg Vorbis mono 44100 and both subtitles · $($lang["newyeargate.$key"])"
}
'PASS original three recordings byte-identical'

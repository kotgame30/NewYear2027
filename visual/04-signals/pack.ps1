$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot/../..").Path
$work=(New-Item -ItemType Directory "$root/build/signals-$([guid]::NewGuid().ToString('N'))").FullName
$pack="$work/pack"
$icons="$root/visual/03-city/WinterIcons.zip"
$voice="$root/release/0.23.0-rc/NewYear2027-Voice-1.21.11.zip"
if((Get-FileHash $icons).Hash -ne 'BC5B0469857048FE8820749808BC88861281AC27AB410490B25DAF3D821B8F35' -or (Get-FileHash $voice).Hash -ne '51CD3D9F98D8D3FE7E5BCF4A02F81025A8BB9C322AE18B03BBFD67160D6566F0'){throw 'Source mismatch'}
[IO.Compression.ZipFile]::ExtractToDirectory($icons,$pack)
[IO.Compression.ZipFile]::ExtractToDirectory($voice,"$work/voice")
Copy-Item "$work/voice/assets/newyeargate" "$pack/assets" -Recurse
$ns="$pack/assets/newyeargate"
New-Item -ItemType Directory "$ns/sounds/cue"|Out-Null
$codec='C:\Program Files\obs-studio\bin\64bit'
if((Get-Item "$codec/avcodec-61.dll").VersionInfo.FileVersion -ne '61.19.101'){throw 'Codec version'}
Add-Type -TypeDefinition ((Get-Content "$root/audio/FestivalVorbis.cs" -Raw).Replace('total<Rate/2','total<Rate/10'))
if(![FestivalVorbis]::SetDllDirectory($codec)){throw 'Codec'}
$prev=[Environment]::CurrentDirectory
$defs=Get-Content "$ns/sounds.json" -Raw|ConvertFrom-Json -AsHashtable
$notes=[ordered]@{ok=@(1046,1568);dark=@(784,587,392);lit=@(523,659,784,1046);end=@(659,523)}
$text=@{ok='Подтверждение';dark='Ёлка погасла';lit='Ёлка зажглась';end='Время вышло, свет вернулся'}
try {
 [Environment]::CurrentDirectory=$work
 foreach($id in $notes.Keys){
  $len=if($id -eq 'ok'){3528}else{7056}
  $bytes=2*$len*$notes[$id].Count
  $w=[IO.BinaryWriter]::new([IO.File]::Create("$work/$id.wav"))
  try{
   $w.Write([Text.Encoding]::ASCII.GetBytes('RIFF'));$w.Write([int](36+$bytes));$w.Write([Text.Encoding]::ASCII.GetBytes('WAVEfmt '))
   $w.Write([int]16);$w.Write([int16]1);$w.Write([int16]1);$w.Write([int]44100);$w.Write([int]88200);$w.Write([int16]2);$w.Write([int16]16)
   $w.Write([Text.Encoding]::ASCII.GetBytes('data'));$w.Write([int]$bytes)
   foreach($hz in $notes[$id]){
    for($i=0;$i -lt $len;$i++){
     $t=$i/$len
     $a=2*[Math]::PI*$hz*$i/44100
     $w.Write([int16](12300*[Math]::Sin([Math]::PI*$t)*[Math]::Exp(-3*$t)*([Math]::Sin($a)+0.21*[Math]::Sin(2*$a))))
    }
   }
  } finally {$w.Dispose()}
  [FestivalVorbis]::Encode("$id.wav","$work/$id.ogg")|Out-Null
  Copy-Item "$work/$id.ogg" "$ns/sounds/cue"
  $defs["cue.$id"]=@{subtitle="newyeargate.cue.$id";sounds=@(@{name="newyeargate:cue/$id";stream=$false})}
 }
 foreach($key in $defs.Keys){
  $file=$defs[$key].sounds[0].name.Replace('newyeargate:','')
  Copy-Item "$ns/sounds/$file.ogg" "$work/check-$key.ogg"
  [FestivalVorbis]::Verify("check-$key.ogg")|Out-Null
 }
} finally {[Environment]::CurrentDirectory=$prev;[FestivalVorbis]::SetDllDirectory($null)|Out-Null}
$defs|ConvertTo-Json -Depth 8|Set-Content "$ns/sounds.json"
foreach($locale in 'ru_ru','en_us'){
 $lang=Get-Content "$ns/lang/$locale.json" -Raw|ConvertFrom-Json -AsHashtable
 foreach($id in $notes.Keys){$lang["newyeargate.cue.$id"]=$text[$id]}
 $lang|ConvertTo-Json|Set-Content "$ns/lang/$locale.json"
}
@{pack=@{description='Зимний город · знаки, звон и голоса';min_format=@(75,0);max_format=@(75,0)}}|ConvertTo-Json -Depth 6|Set-Content "$pack/pack.mcmeta"
[IO.Compression.ZipFile]::CreateFromDirectory($pack,"$work/WinterSignals.zip")
Copy-Item "$work/WinterSignals.zip" $PSScriptRoot
Write-Output $work

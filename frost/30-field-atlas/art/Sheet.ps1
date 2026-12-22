$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Drawing
$img=[Drawing.Bitmap]::new(16,16)
$colors=@{k='3a2a27';s='98704c';w='ffefc7';o='dbb877';b='386275';g='739071';r='8d342b';f='d75d36';a='ffa03c'}
$rows=@(
'................',
'...........kkkk.',
'.......kkkkwwwsk',
'...kkkkwwwwbwosk',
'.kkwwwwwggwbwosk',
'.kwowggggwbbwoak',
'.kwgggwwbbbwwoak',
'.kwwwbbbwwwrrros',
'.kwbbwwoowrrfrro',
'.kwbwoowwrrfafrk',
'.kwwoowwworfrrrk',
'.kwwwwooossrrrk.',
'.kwooossskrkork.',
'.kssskkk.kk..kk.',
'..kkk...........',
'................')
for($y=0;$y -lt 16;$y++){for($x=0;$x -lt 16;$x++){
 $v=[string]$rows[$y][$x]
 if($colors.ContainsKey($v)){$img.SetPixel($x,$y,[Drawing.ColorTranslator]::FromHtml('#'+$colors[$v]))}
}}
$dir=[IO.Path]::GetFullPath("$PSScriptRoot/../resources/assets/frost_private_atlas/textures/item")
[IO.Directory]::CreateDirectory($dir)|Out-Null
$img.Save("$dir/field_sheet.png",[Drawing.Imaging.ImageFormat]::Png)
$img.Dispose()
# Tint only the wax embossing, using one mask on the universal sheet's existing model.
$wax=[Drawing.Bitmap]::new(16,16)
$greys=@{r=99;f=194;a=255}
for($y=7;$y -lt 14;$y++){for($x=9;$x -lt 16;$x++){
 $shade=$greys[[string]$rows[$y][$x]]
 if($null -ne $shade){$wax.SetPixel($x,$y,[Drawing.Color]::FromArgb(255,$shade,$shade,$shade))}
}}
$wax.Save("$dir/field_wax.png",[Drawing.Imaging.ImageFormat]::Png)
$wax.Dispose()
$white=[Drawing.Bitmap]::new(1,1)
$white.SetPixel(0,0,[Drawing.Color]::White)
$white.Save("$dir/../ink.png",[Drawing.Imaging.ImageFormat]::Png)
$white.Dispose()

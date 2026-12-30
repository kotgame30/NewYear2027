Add-Type -AssemblyName System.Drawing
$bmp=[Drawing.Bitmap]::new(32,32)
for($x=0;$x -lt 32;$x++){for($y=0;$y -lt 32;$y++){
 $a=$x+$y;$d=$x-$y;$b=[Math]::Abs($d);$color=''
 if($a -ge 3 -and $a -le 22 -and $b -le 2){$color=if($b -eq 2){'161b30'}elseif($a%4 -eq 0){'995939'}else{'482635'}}
 if($a -ge 20 -and $a -le 61 -and $b -le [Math]::Min(5,[Math]::Floor((62-$a)/2))){
  $color=switch($d){-5{'1b2a46'} -4{'f1fffe'} -3{'bae2f2'} -2{'88b2d8'} -1{'54729f'} 0{'243453'} 1{'385277'} 2{'587aab'} 3{'80a6ce'} 4{'b0d7ed'} 5{'19243e'}}
  if($b -eq 0 -and $a -in 30,32,36,48){$color='69fafa'}
  if($a -gt 51 -and $b -eq [Math]::Floor((62-$a)/2)){$color='273a58'}
 }
 $q=[Math]::Abs($a-20+[Math]::Max(0,$b-6)*.7)
 if($b -le 10 -and $q -le 3){$color=if($q -ge 2 -or $b -eq 10){'291e29'}elseif($a -ge 20){'ffd578'}else{'a96634'}}
 if($b -le 4 -and [Math]::Abs($a-21) -le 4){$color=if($b -ge 3 -or [Math]::Abs($a-21) -ge 3){'aa733a'}elseif($b -le 1){'82ffff'}else{'145066'}}
 if($a -ge 2 -and $a -le 7 -and $b -le 3){$color=if($b -eq 3 -or $a -eq 2){'271b26'}elseif($b -le 1){'ffce65'}else{'94572d'}}
 if($color){$bmp.SetPixel($x,31-$y,[Drawing.ColorTranslator]::FromHtml('#'+$color))}
}}
$bmp.Save("$PSScriptRoot/res/assets/frosteye/textures/item/northern_claymore.png",[Drawing.Imaging.ImageFormat]::Png);$bmp.Dispose()

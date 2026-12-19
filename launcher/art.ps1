# Rebuild the original ice peaks / lantern badge. No external files or fonts.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
function Add-Facet([string]$Color,[float[]]$XY) {
    $brush = [Drawing.SolidBrush]::new([Drawing.ColorTranslator]::FromHtml($Color))
    $pts = [Drawing.PointF[]]::new($XY.Length/2)
    for ($i=0; $i -lt $pts.Length;$i++) { $pts[$i]=[Drawing.PointF]::new($XY[2*$i],$XY[2*$i+1]) }
    $g.FillPolygon($brush,$pts)
    $brush.Dispose()
}
$sizes = @(16,20,24,32,40,48,64,96,128,256)
$images = [Collections.Generic.List[byte[]]]::new()
foreach ($px in $sizes) {
    $picture = [Drawing.Bitmap]::new($px,$px)
    $g = [Drawing.Graphics]::FromImage($picture)
    $g.SmoothingMode=[Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.ScaleTransform($px/32,$px/32)
    Add-Facet '#081933' (0,5, 5,0, 27,0, 32,5, 32,27, 27,32, 5,32, 0,27)
    Add-Facet '#18426D' (0,5, 5,0, 27,0, 32,5, 32,14, 16,26, 0,14)
    Add-Facet '#47D6FA' (1,6, 8,9, 12,20, 16,13, 20,20, 24,9, 31,6, 23,26, 20,29, 16,22, 12,29, 9,26)
    Add-Facet '#E2FBFF' (1,6, 8,9, 13,22, 7,16)
    Add-Facet '#E2FBFF' (31,6, 24,9, 19,22, 25,16)
    Add-Facet '#A6F8FF' (12,20, 16,13, 20,20, 16,18)
    Add-Facet '#FFAC43' (16,2, 20,7, 16,12, 12,7)
    Add-Facet '#FFE89C' (16,2, 16,9, 12,7)
    $stream=[IO.MemoryStream]::new()
    $picture.Save($stream,[Drawing.Imaging.ImageFormat]::Png)
    $images.Add($stream.ToArray())
    if($px -eq 128){[IO.File]::WriteAllBytes("$PSScriptRoot/assets/crest.png",$stream.ToArray())}
    $stream.Dispose()
    $g.Dispose()
    $picture.Dispose()
}
$writer=[IO.BinaryWriter]::new([IO.File]::Create("$PSScriptRoot/assets/frost.ico"))
try {
    $writer.Write([UInt16]0)
    $writer.Write([UInt16]1)
    $writer.Write([UInt16]$sizes.Count)
    $pos=6+16*$sizes.Count
    for($i=0;$i -lt $sizes.Count;$i++){
        $d=[byte]($sizes[$i]%256)
        $writer.Write([byte[]]($d,$d,0,0))
        $writer.Write([UInt16]1)
        $writer.Write([UInt16]32)
        $writer.Write([int]$images[$i].Length)
        $writer.Write([int]$pos)
        $pos+=$images[$i].Length
    }
    foreach($bytes in $images){$writer.Write($bytes)}
}finally{$writer.Dispose()}

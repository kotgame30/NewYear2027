$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$root=$PSScriptRoot
$inputs=@('LuckyGroundwork.jar','WinterSurvival.zip','lucky-sites.tsv','SHA256SUMS.txt',
    'preview-neoforge.ps1','README.md','ACCEPTANCE.md')
$world=[IO.Compression.ZipFile]::OpenRead("$root/WinterSurvival.zip")
try {
    foreach($entry in $world.Entries){
        $name=$entry.FullName.Replace('\','/')
        if($name -notmatch '^WinterSurvival/' -or $name -match '(^|/)\.\.(/|$)|(^|/)(playerdata|advancements|stats|logs|ops\.json|whitelist\.json|session\.lock|lucky-integrated\.nbt|server\.properties)(/|$)|\.jar$'){
            throw "Unexpected map entry $name"
        }
    }
    if(@($world.Entries | Where-Object {$_.FullName -match '[/\\]level\.dat$'}).Count -ne 1){throw 'Map missing level.dat'}
}finally{$world.Dispose()}
$temp=(New-Item -ItemType Directory "$root/runs/package-$([guid]::NewGuid().ToString('N'))").FullName
$archive="$root/LuckySurvival-0.3.0-local.zip"
$pending="$temp/LuckySurvival-0.3.0-local.zip"
$bundle=[IO.Compression.ZipFile]::Open($pending,[IO.Compression.ZipArchiveMode]::Create)
try {
    foreach($name in $inputs){
        [void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile($bundle,"$root/$name",$name,[IO.Compression.CompressionLevel]::Optimal)
    }
}finally{$bundle.Dispose()}
Copy-Item -LiteralPath $pending -Destination $archive -Force
(Get-FileHash -LiteralPath $archive).Hash+'  '+(Split-Path $archive -Leaf) | Set-Content "$root/BUNDLE-SHA256.txt"
Write-Output ("LUCKY ARCHIVE PASS "+(Get-Content "$root/BUNDLE-SHA256.txt"))

param([string]$BundleDirectory=$PSScriptRoot)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$root=(Resolve-Path -LiteralPath $BundleDirectory).Path
$inputs=@('LuckyGroundwork.jar','WinterSurvival.zip','lucky-sites.tsv','SHA256SUMS.txt',
    'preview-neoforge.ps1','gunsmod.ps1','install-guest-plus.ps1','README.md','ACCEPTANCE.md')
$map="$root/WinterSurvival.zip"
if (!(Test-Path -LiteralPath $map -PathType Leaf)) { $map="$PSScriptRoot/../11-lucky-survival/WinterSurvival.zip" }
foreach ($line in Get-Content -LiteralPath "$root/SHA256SUMS.txt") {
    $hash,$name=$line -split '  ',2
    $item=if($name -eq 'WinterSurvival.zip'){$map}else{"$root/$name"}
    if ((Get-FileHash -LiteralPath $item).Hash -ne $hash) { throw "Hash mismatch: $name" }
}
$world=[IO.Compression.ZipFile]::OpenRead($map)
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
$archive="$root/FrostWar-0.7.2-local.zip"
$pending="$temp/FrostWar-0.7.2-local.zip"
$bundle=[IO.Compression.ZipFile]::Open($pending,[IO.Compression.ZipArchiveMode]::Create)
try {
    foreach($name in $inputs){
        $file=if($name -eq 'WinterSurvival.zip'){$map}else{"$root/$name"}
        $entry=$bundle.CreateEntry($name,[IO.Compression.CompressionLevel]::Optimal)
        $entry.LastWriteTime=[DateTimeOffset]::new(2000,1,1,0,0,0,[TimeSpan]::Zero)
        $source=[IO.File]::OpenRead($file)
        try {
            $stream=$entry.Open()
            try { $source.CopyTo($stream) } finally { $stream.Dispose() }
        } finally { $source.Dispose() }
    }
}finally{$bundle.Dispose()}
Copy-Item -LiteralPath $pending -Destination $archive -Force
(Get-FileHash -LiteralPath $archive).Hash+'  '+(Split-Path $archive -Leaf) | Set-Content "$root/BUNDLE-SHA256.txt"
Write-Output ("LUCKY ARCHIVE PASS "+(Get-Content "$root/BUNDLE-SHA256.txt"))

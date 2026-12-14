$ErrorActionPreference='Stop'
$base=Join-Path $PSScriptRoot '../../FW-05/guest'
$folder=New-Item -ItemType Directory -Force -Path "$PSScriptRoot/runs/guest-$([guid]::NewGuid().ToString('N'))"
$profile=New-Item -ItemType Directory -Path "$folder/Base"
foreach($name in 'Install.ps1','options.txt','SHA256SUMS.txt','START.txt'){
    Copy-Item -LiteralPath "$base/$name" -Destination $profile.FullName
}
foreach($name in 'GUEST-PLUS.txt','install-guest-plus.ps1','gunsmod.ps1'){
    Copy-Item -LiteralPath "$PSScriptRoot/$name" -Destination $folder.FullName
}
$zip="$PSScriptRoot/FrostWar-0.7.0-guest-plus.zip"
Compress-Archive -Path "$folder/*" -DestinationPath $zip -Force
Write-Output ((Get-FileHash -LiteralPath $zip).Hash+'  '+(Split-Path $zip -Leaf))

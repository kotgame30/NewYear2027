param([Parameter(Mandatory=$true)][string]$Directory,[switch]$Fetch)
$ErrorActionPreference='Stop'
function Read-AddonDigest([string]$Path) {
    $stream=[IO.File]::OpenRead($Path)
    $sha=[Security.Cryptography.SHA256]::Create()
    try { [BitConverter]::ToString($sha.ComputeHash($stream)).Replace('-','') }
    finally { $sha.Dispose(); $stream.Dispose() }
}
$file=Join-Path $Directory 'gun_mods-1.0.0-neoforge-1.21.8 (1).jar'
$url='https://cdn.modrinth.com/data/h0gbaLdL/versions/yPc34FH8/gun_mods-1.0.0-neoforge-1.21.8%20%281%29.jar'
$hash='0B519D793B0D9CCFBF092FC43B362044B6AB79C11BE7AD35F2F4C274D4083C4F'
if ($Fetch -and !(Test-Path -LiteralPath $file)){
    $temp="$file.$([guid]::NewGuid().ToString('N')).part"
    try {
        & curl.exe --fail --location --silent --show-error --proto '=https' --retry 2 --max-time 120 --output $temp $url
        if ($LASTEXITCODE -or (Read-AddonDigest $temp) -ne $hash){throw 'GunsMod download failed'}
        [IO.File]::Move($temp,$file)
    } finally {
        if (Test-Path -LiteralPath $temp){Remove-Item -LiteralPath $temp}
    }
}
if ((Read-AddonDigest $file) -ne $hash){throw 'Unexpected GunsMod hash'}
Write-Output $file

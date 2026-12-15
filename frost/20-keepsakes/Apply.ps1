param(
    [Parameter(Mandatory)][string]$Tree,
    [ValidateSet('0.8.10','0.9.0')][string]$Edition
)
$ErrorActionPreference='Stop'
# Called by Build-Beaver after assembling all five NPCs in its temporary source tree.
if(!(Test-Path "$Tree/hooks.patch") -or !(Test-Path "$Tree/groundwork/BeaverMine.java")){
    throw 'Expected the stage 19 temporary build tree'
}
foreach($file in Get-ChildItem "$Tree/groundwork/assets/luckygroundwork/lang/*.json"){
    [IO.File]::WriteAllText($file.FullName,[IO.File]::ReadAllText($file.FullName).Replace("`r`n","`n"))
}
$parts=@('bird')
if($Edition -eq '0.9.0'){$parts+='overlay'}
foreach($layer in $parts){
    Copy-Item -Path "$PSScriptRoot/$layer/*" -Destination $Tree -Recurse -Force
    $patch="$layer.patch"
    [IO.File]::WriteAllText("$Tree/$patch",[IO.File]::ReadAllText("$PSScriptRoot/$patch").Replace("`r`n","`n"))
    & git -C $Tree apply --no-index --whitespace=error $patch
    if($LASTEXITCODE){throw "Stage 20 source mismatch. Review $patch."}
}

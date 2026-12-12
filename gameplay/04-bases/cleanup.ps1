param([Parameter(Mandatory)][string]$Path,[Parameter(Mandatory)][string]$Case)
$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot/../../build").Path
$dir=Get-Item -LiteralPath $Path
if($dir.Parent.FullName -ne $root -or $dir.Name -notmatch '^map-(lobby|market|quest)-bases-[0-9a-f]{32}$' -or
   $dir.FullName -ne $Path -or $Case -notmatch '^[a-z0-9-]+$' -or
   (Get-Content "$PSScriptRoot/logs/created.txt") -notcontains $Path){throw 'Not this run'}
if($dir.Attributes -band [IO.FileAttributes]::ReparsePoint -or (Get-ChildItem -LiteralPath $Path -Recurse -Force -Attributes ReparsePoint)){throw 'Unexpected link'}
$log="$Path/logs/latest.log"
if(!(Select-String 'Stopping server' $log) -or !(Select-String 'All dimensions are saved' $log) -or !(Select-String 'Starting Minecraft server on 127.0.0.1:' $log)){throw 'No clean stop'}
$copy="$PSScriptRoot/logs/$Case.paper.log"
if(Test-Path -LiteralPath $copy){throw 'Evidence already exists'}
Copy-Item -LiteralPath $log -Destination $copy
$hash=(Get-FileHash -LiteralPath "$Path/plugins/NewYearGate.jar").Hash
if((Get-FileHash $copy).Hash -ne (Get-FileHash $log).Hash){throw 'Copy failed'}
Remove-Item -LiteralPath $dir.FullName -Force -Recurse
"$Case $hash stopped and removed $Path"|Tee-Object -Append -FilePath "$PSScriptRoot/logs/cleanup.txt"




$ErrorActionPreference='Stop'
$folder=Get-Content "$PSScriptRoot/logs/paint.log" -Tail 1
if(!(Test-Path "$folder/changes.tsv") -or !(Select-String -Path "$folder/logs/latest.log" -Pattern 'Stopping server')){throw 'Missing saved map'}
$export=New-Item -ItemType Directory "$folder/export/NewYear2027"
foreach($part in 'level.dat','region','poi','data','datapacks','entities'){
    Copy-Item "$folder/NewYear2027/$part" $export.FullName -Recurse
}
[IO.Compression.ZipFile]::CreateFromDirectory("$folder/export","$PSScriptRoot/WinterCity.zip")


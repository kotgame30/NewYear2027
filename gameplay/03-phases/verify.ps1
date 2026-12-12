$ErrorActionPreference='Stop'
$base=[IO.Compression.ZipFile]::OpenRead((Resolve-Path "$PSScriptRoot/../02-economy/NewYearGate-economy.jar"))
$built=[IO.Compression.ZipFile]::OpenRead((Resolve-Path "$PSScriptRoot/NewYearGate-phases.jar"))
function Read-EntryHash($entry){
    $s=$entry.Open()
    try{(Get-FileHash -InputStream $s).Hash}finally{$s.Dispose()}
}
try{
    $count=0
    foreach($file in Get-ChildItem "$PSScriptRoot/classes-8a9ac12d37c648a389327179ba9d5b08/ny" -File){
        if((Read-EntryHash $base.GetEntry("ny/"+$file.Name)) -ne (Get-FileHash -LiteralPath $file.FullName).Hash){throw $file.Name}
        $count++
    }
    "Baseline recompiled: $count classes byte-identical"
    foreach($f in $base.Entries){
        $n=$f.FullName
        $candidate=$built.GetEntry($n)
        if(!$candidate){throw $n}
        if(!$f.Name){continue}
        if((Read-EntryHash $f) -ne (Read-EntryHash $candidate)){
            if($n -notmatch '^(plugin.yml|ny/(Festival|FestivalMarket|FestivalEvents)(\$.*)?\.class)$'){throw $n}
            "Changed $n"
        }
    }
    foreach($f in $built.Entries){
        if(!$base.GetEntry($f.FullName)){
            if($f.FullName -notmatch '^ny/MatchPhases(\$.*)?\.class$'){throw $f.FullName}
            "Added "+$f.FullName
        }
    }
    "PASS all other entries byte-identical"
}finally{$base.Dispose();$built.Dispose()}



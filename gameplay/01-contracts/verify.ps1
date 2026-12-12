$ErrorActionPreference='Stop'
$base=[IO.Compression.ZipFile]::OpenRead((Resolve-Path "$PSScriptRoot/../../visual/05-release/NewYearGate-signals.jar"))
$built=[IO.Compression.ZipFile]::OpenRead((Resolve-Path "$PSScriptRoot/NewYearGate-contracts.jar"))
function Read-EntryHash($entry){
    $s=$entry.Open()
    try{(Get-FileHash -InputStream $s).Hash}finally{$s.Dispose()}
}
try{
    $count=0
    foreach($file in Get-ChildItem "$PSScriptRoot/classes-f292d629192749ccb8d256c041f775f3/ny" -File){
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
            if($n -notmatch '^(plugin.yml|ny/(FestivalGame|FestivalLobby|FestivalEvents)(\$.*)?\.class)$'){throw $n}
            "Changed $n"
        }
    }
    foreach($f in $built.Entries){
        if(!$base.GetEntry($f.FullName)){
            if($f.FullName -notmatch '^ny/Contracts(\$.*)?\.class$'){throw $f.FullName}
            "Added "+$f.FullName
        }
    }
    "PASS all other entries byte-identical"
}finally{$base.Dispose();$built.Dispose()}

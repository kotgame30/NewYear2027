$ErrorActionPreference='Stop'
$base=[IO.Compression.ZipFile]::OpenRead((Resolve-Path "$PSScriptRoot/../03-phases/NewYearGate-phases.jar"))
$built=[IO.Compression.ZipFile]::OpenRead((Resolve-Path "$PSScriptRoot/NewYearGate-bases.jar"))
function Read-EntryHash($entry){
    $s=$entry.Open()
    try{(Get-FileHash -InputStream $s).Hash}finally{$s.Dispose()}
}
try{
    foreach($f in $base.Entries){
        $n=$f.FullName
        $candidate=$built.GetEntry($n)
        if(!$candidate){throw $n}
        if(!$f.Name){continue}
        if((Read-EntryHash $f) -ne (Read-EntryHash $candidate)){
            if($n -notmatch '^(plugin.yml|ny/(Festival|FestivalMarket|FestivalZones)(\$.*)?\.class)$'){throw $n}
            "Changed $n"
        }
    }
    foreach($f in $built.Entries){
        if(!$base.GetEntry($f.FullName)){
            if($f.FullName -notmatch '^ny/Festival\$(Homes|Site)\.class$'){throw $f.FullName}
            "Added "+$f.FullName
        }
    }
    "PASS all other entries byte-identical"
}finally{$base.Dispose();$built.Dispose()}




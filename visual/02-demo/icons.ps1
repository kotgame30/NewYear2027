$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Drawing
$pack=Join-Path $PSScriptRoot 'pack'
foreach($dir in 'minecraft/items','winter/models/item','winter/textures/item'){
    New-Item -ItemType Directory -Force "$pack/assets/$dir" | Out-Null
}
@{pack=@{description='Зимняя улица · знаки удачи'; min_format=@(75,0);max_format=@(75,0)}} | ConvertTo-Json -Depth 6 | Set-Content "$pack/pack.mcmeta"
$icons=@{
    snowball=@('................','................','.....ww..ww.....','....wbbwwbbw....','....wwwaawww....','..wwwwwaawwwww..','..wbbbaaaabbbw..','..wwwwwaawwwww..','...wbbbaabbbr...','...wbbbaabbbr...','...wbbbaabbbr...','...wbbbaabbbr...','...wrrrrrrrrr...','................','................','................')
    amethyst_shard=@('.......ww.......','..a...waaw...a..','..a...waaw...a..','aaaa.waaaaw.aaaa','..a.waawwaaw.a..','...waawppwaaw...','..waawppppwaaw..','.waawppwwppwaaw.','.waawppwwppwaaw.','..waawppppwaaw..','...waawppwaaw...','..a.waawwaaw.a..','aaaa.waaaaw.aaaa','..a...waaw...a..','......waaw......','.......ww.......')
    magma_cream=@('.......aa.......','......arra......','......arra......','.....arrrra.....','.....arwwra.....','....arrwwrra....','....arrwwrra....','...arrrwwrrra...','...arrrwwrrra...','..arrrrrrrrrra..','..arrrrwwrrrra..','.arrrrrwwrrrrra.','.arrrrrrrrrrrra.','aaaaaaaaaaaaaaaa','................','................')
}
$palette=@{w='#FFF8DF';a='#FFC549';b='#4EC4D6';r='#A42D32';p='#7946C7'}
foreach($id in $icons.Keys){
    $pixels=$icons[$id]
    $image=[Drawing.Bitmap]::new(16,16)
    for($y=0;$y -lt 16;$y++){
        if($pixels[$y].Length -ne 16){throw "$id row $y"}
        for($x=0;$x -lt 16;$x++){
            $c=[string]$pixels[$y][$x]
            if($c -ne '.'){$image.SetPixel($x,$y,[Drawing.ColorTranslator]::FromHtml($palette[$c]))}
        }
    }
    $image.Save("$pack/assets/winter/textures/item/$id.png",[Drawing.Imaging.ImageFormat]::Png)
    $image.Dispose()
    @{parent='minecraft:item/generated';textures=@{layer0="winter:item/$id"}} | ConvertTo-Json -Depth 6 | Set-Content "$pack/assets/winter/models/item/$id.json"
    $model=@{type='minecraft:select';property='minecraft:custom_model_data';index=0
        cases=@(@{when='winter_demo';model=@{type='minecraft:model';model="winter:item/$id"}})
        fallback=@{type='minecraft:model';model="minecraft:item/$id"}}
    @{model=$model} | ConvertTo-Json -Depth 10 | Set-Content "$pack/assets/minecraft/items/$id.json"
}
[IO.Compression.ZipFile]::CreateFromDirectory($pack,"$PSScriptRoot/WinterIcons.zip")

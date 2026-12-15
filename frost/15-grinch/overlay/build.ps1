param(
    [string]$JdkDirectory = "$PSScriptRoot/../../../jdk-21.0.13.1+2",
    [string]$LibrariesDirectory = "$PSScriptRoot/runtime/libraries",
    [string]$OutputDirectory = $PSScriptRoot,
    [string]$ClientDirectory = "$PSScriptRoot/client",
    [string]$GeckoLibJar,
    [switch]$CheckRules
)
$ErrorActionPreference = 'Stop'

$jdk = (Resolve-Path -LiteralPath "$JdkDirectory/bin").Path
$libraries = (Resolve-Path -LiteralPath $LibrariesDirectory).Path
$neo = "$libraries/net/neoforged/neoforge/21.1.268"
$requiredJars = @(
    "$neo/neoforge-21.1.268-server.jar"
    "$neo/neoforge-21.1.268-universal.jar"
    "$libraries/net/minecraft/server/1.21.1-20240808.144430/server-1.21.1-20240808.144430-srg.jar"
)
$outputPath = (New-Item -ItemType Directory -Path $OutputDirectory -Force).FullName
$modJar = "$outputPath/LuckyGroundwork.jar"
$source = "$PSScriptRoot/groundwork"
$classPath = @(Resolve-Path -LiteralPath $requiredJars | ForEach-Object Path)
$classPath += @(Get-ChildItem -LiteralPath $libraries -Filter '*.jar' -Recurse -File |
    Where-Object { $_.FullName -notlike '*net\minecraft\server\*' -and $_.FullName -notlike '*neoforged\neoforge\21.1.268*' } |
    Sort-Object FullName | ForEach-Object FullName)

$work = (New-Item -ItemType Directory "$PSScriptRoot/runs/build-$([guid]::NewGuid().ToString('N'))").FullName
$classes = (New-Item -ItemType Directory "$work/classes").FullName
$sources = (Get-ChildItem -LiteralPath $source -Filter '*.java' -File).FullName
# A full NeoForge class path can exceed the Windows command line length limit.
$classPath += (Resolve-Path -LiteralPath $GeckoLibJar).Path
$arguments = '-cp "' + ($classPath -join ';').Replace('\','/') + '"'
[IO.File]::WriteAllText("$work/javac.args", $arguments)
& "$jdk/javac.exe" --release 21 -encoding UTF-8 -Xmaxerrs 250 -proc:none "@$work/javac.args" -d $classes $sources
if ($LASTEXITCODE) { throw 'Compile failed' }

# Compile the screen separately. Common code must remain loadable on a dedicated server.
$clientLibraries = (Resolve-Path -LiteralPath "$ClientDirectory/libraries").Path
$clientNeo = "$clientLibraries/net/neoforged/neoforge/21.1.268"
$clientJars = @(
    "$clientNeo/neoforge-21.1.268-client.jar"
    "$clientNeo/neoforge-21.1.268-universal.jar"
    "$clientLibraries/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar"
)
$clientPath = @($classes) + @(Resolve-Path -LiteralPath $clientJars | ForEach-Object Path) +
    @($classPath | Where-Object { $_ -notmatch 'neoforge-21\.1\.268-(server|universal)\.jar$|server-1\.21\.1-.+-srg\.jar$' })
$arguments = '-cp "' + ($clientPath -join ';').Replace('\','/') + '"'
[IO.File]::WriteAllText("$work/client.args", $arguments)
$screens = (Get-ChildItem -LiteralPath "$source/ui" -Filter '*.java' -File).FullName
& "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none "@$work/client.args" -d $classes $screens
if ($LASTEXITCODE) { throw 'Client screen compile failed' }

if ($CheckRules) {
    $tests = (New-Item -ItemType Directory "$work/checks").FullName
    $arguments = '-cp "' + ((@($tests,$classes) + $classPath) -join ';').Replace('\','/') + '"'
    [IO.File]::WriteAllText("$work/tests.args", $arguments)
    & "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none "@$work/tests.args" -d $tests "$PSScriptRoot/probe/AtlasLibraryCheck.java" "$PSScriptRoot/probe/LuckyTableTest.java"
    if ($LASTEXITCODE) { throw 'Test compile failed' }
    Push-Location $work
    try {
        foreach ($suite in 'groundwork.AtlasLibraryCheck','groundwork.LuckyTableTest') {
            & "$jdk/java.exe" -ea "@$work/tests.args" $suite
            if ($LASTEXITCODE) { throw "Failed $suite" }
        }
    } finally { Pop-Location }
}

New-Item -ItemType Directory "$classes/META-INF" | Out-Null
Copy-Item -LiteralPath "$source/neoforge.mods.toml" -Destination "$classes/META-INF"
Copy-Item -LiteralPath "$source/luckygroundwork.mixins.json","$source/lucky-integrated.properties" -Destination $classes
Copy-Item -LiteralPath "$source/assets","$source/data" -Destination $classes -Recurse
# Normalize checkout line endings and ZIP timestamps for repeatable builds with the same JDK.
Get-ChildItem -LiteralPath $classes -Recurse -File | Where-Object Extension -In '.toml','.json','.properties' | ForEach-Object {
    $text = [IO.File]::ReadAllText($_.FullName)
    [IO.File]::WriteAllText($_.FullName, $text.Replace("`r`n", "`n"))
}
& "$jdk/jar.exe" --create --date=2000-01-01T00:00:00Z --file "$work/build.jar" -C $classes .
if ($LASTEXITCODE) { throw 'Packaging failed' }


Copy-Item -LiteralPath "$work/build.jar" -Destination $modJar -Force
Get-FileHash -LiteralPath $modJar | ForEach-Object { $_.Hash + '  LuckyGroundwork.jar' } |
    Set-Content -LiteralPath "$outputPath/SHA256SUMS.txt" -Encoding Ascii

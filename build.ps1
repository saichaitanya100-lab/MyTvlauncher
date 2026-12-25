$ErrorActionPreference = "Stop"

$proj = "d:\TV\MyTvlauncher"
$toolchain = "d:\TV\toolchain"
$sdk = "$toolchain\android-sdk"
$jdk = Get-ChildItem "$toolchain\jdk17" -Directory | Select-Object -First 1 -ExpandProperty FullName
if (-not $jdk) { throw "JDK not found under $toolchain\jdk17" }

$env:JAVA_HOME = $jdk
$env:PATH = "$jdk\bin;$env:PATH"

$buildTools = Get-ChildItem "$sdk\build-tools" -Directory | Sort-Object Name -Descending | Select-Object -First 1 -ExpandProperty FullName
if (-not $buildTools) { throw "Android build-tools not found under $sdk\build-tools" }

$platformJar = "$sdk\platforms\android-30\android.jar"
if (-not (Test-Path $platformJar)) { throw "android-30 platform jar not found at $platformJar" }

$aapt2 = "$buildTools\aapt2.exe"
$d8 = "$buildTools\d8.bat"
$zipalign = "$buildTools\zipalign.exe"
$apksigner = "$buildTools\apksigner.bat"
$javac = "$jdk\bin\javac.exe"
$keytool = "$jdk\bin\keytool.exe"

$out = "$proj\build"
if (Test-Path $out) { Remove-Item -Recurse -Force $out }
New-Item -ItemType Directory -Force -Path "$out\gen", "$out\obj", "$out\dex" | Out-Null

Write-Host "[1/6] Compiling resources with aapt2..."
& $aapt2 compile --dir "$proj\res" -o "$out\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Host "[2/6] Linking resources and generating R.java..."
& $aapt2 link `
    -I $platformJar `
    --manifest "$proj\AndroidManifest.xml" `
    --java "$out\gen" `
    --min-sdk-version 24 `
    --target-sdk-version 30 `
    --auto-add-overlay `
    -o "$out\unsigned.apk" `
    "$out\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Host "[3/6] Compiling Java sources..."
$javaFiles = @(
    Get-ChildItem -Path "$proj\src" -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
    Get-ChildItem -Path "$out\gen" -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
)
& $javac -encoding UTF-8 -source 8 -target 8 -classpath $platformJar -d "$out\obj" $javaFiles
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Host "[4/6] Dexing bytecode with d8..."
$classFiles = Get-ChildItem -Path "$out\obj" -Recurse -Filter "*.class" | ForEach-Object { $_.FullName }
& $d8 --min-api 24 --lib $platformJar --output "$out\dex" $classFiles
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Host "[5/6] Packaging classes.dex & zipaligning..."
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open("$out\unsigned.apk", [System.IO.Compression.ZipArchiveMode]::Update)
[System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, "$out\dex\classes.dex", "classes.dex") | Out-Null
$zip.Dispose()

& $zipalign -f -p 4 "$out\unsigned.apk" "$out\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

Write-Host "[6/6] Signing APK..."
$keystore = "$proj\mytvlauncher.keystore"
if (-not (Test-Path $keystore)) {
    & $keytool -genkeypair -v `
        -keystore $keystore `
        -storepass android123 `
        -keypass android123 `
        -alias MyTvlauncher `
        -keyalg RSA -keysize 2048 -validity 10000 `
        -dname "CN=MyTvlauncher,O=Local,C=US"
    if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
}

$finalApk = "d:\TV\MyTvlauncher.apk"
& $apksigner sign `
    --ks $keystore `
    --ks-key-alias MyTvlauncher `
    --ks-pass pass:android123 `
    --key-pass pass:android123 `
    --v1-signing-enabled true `
    --v2-signing-enabled true `
    --v3-signing-enabled true `
    --out $finalApk `
    "$out\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

& $apksigner verify $finalApk
if ($LASTEXITCODE -ne 0) { throw "apksigner verify failed" }

$sizeKb = [math]::Round((Get-Item $finalApk).Length / 1KB, 1)
Write-Host "`nSUCCESS! Built and signed: $finalApk ($sizeKb KB)"

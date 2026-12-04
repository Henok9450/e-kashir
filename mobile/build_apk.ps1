$ErrorActionPreference = "Stop"

$jdkBin = "C:\Users\Administrator\tools\jdk-17\jdk-17.0.12+7\bin"
$env:JAVA_HOME = "C:\Users\Administrator\tools\jdk-17\jdk-17.0.12+7"
$env:PATH = "$jdkBin;$env:PATH"

$sdk = "C:\Users\Administrator\tools\android-sdk"
$buildTools = "$sdk\build-tools\34.0.0"
$platform = "$sdk\platforms\android-36"

Write-Host "=== e-Kashir (e-ካሸር) Autonomous Android APK Release Build ===" -ForegroundColor Cyan

$buildDir = "C:\Users\Administrator\e-Kashir\mobile\build_out"
if (Test-Path $buildDir) { Remove-Item $buildDir -Recurse -Force }
New-Item -ItemType Directory -Force -Path "$buildDir\res", "$buildDir\compiled_res", "$buildDir\classes", "$buildDir\dex" | Out-Null

$resDir = "C:\Users\Administrator\e-Kashir\mobile\app\src\main\res"
$assetsDir = "C:\Users\Administrator\e-Kashir\mobile\app\src\main\assets"
$manifest = "C:\Users\Administrator\e-Kashir\mobile\app\src\main\AndroidManifest.xml"

# 1. Compile Resources with AAPT2
Write-Host "1. Compiling resources with AAPT2..."
& "$buildTools\aapt2.exe" compile --dir $resDir -o "$buildDir\compiled_res"

# 2. Link Resources with AAPT2 and generate R.java
Write-Host "2. Linking resources and generating R.java..."
$flatFiles = Get-ChildItem "$buildDir\compiled_res\*.flat" | ForEach-Object { $_.FullName }
$aaptArgs = @("link", "-o", "$buildDir\base.apk", "-I", "$platform\android.jar", "--manifest", $manifest, "--min-sdk-version", "24", "--target-sdk-version", "36", "--version-code", "1", "--version-name", "1.0.0", "--java", "$buildDir\gen")
if (Test-Path $assetsDir) {
    $aaptArgs += @("-A", $assetsDir)
}
$aaptArgs += $flatFiles
$aaptArgs += "--auto-add-overlay"
& "$buildTools\aapt2.exe" $aaptArgs

# 3. Compile Java Source files including generated R.java
Write-Host "3. Compiling Java classes..."
$javaFiles = Get-ChildItem -Path "$buildDir\gen", "C:\Users\Administrator\e-Kashir\mobile\app\src\main\java" -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
if ($javaFiles) {
    & "$jdkBin\javac.exe" -encoding UTF-8 -d "$buildDir\classes" -cp "$platform\android.jar" $javaFiles
}

# 4. Create classes.dex using D8
Write-Host "4. Dexing bytecode with D8..."
# Package compiled classes into jar first to avoid Windows command line length limits
& "$jdkBin\jar.exe" -cf "$buildDir\classes.jar" -C "$buildDir\classes" .
& "$buildTools\d8.bat" --output "$buildDir\dex" --lib "$platform\android.jar" "$buildDir\classes.jar"

# Add classes.dex into APK
Set-Location "$buildDir\dex"
& "$jdkBin\jar.exe" -uf "$buildDir\base.apk" classes.dex
Set-Location "C:\Users\Administrator\e-Kashir"

# 5. Align APK with Zipalign
Write-Host "5. Zipaligning APK..."
$alignedApk = "C:\Users\Administrator\e-Kashir\mobile\ekashir-release-aligned.apk"
if (Test-Path $alignedApk) { Remove-Item $alignedApk -Force }
& "$buildTools\zipalign.exe" -v -p 4 "$buildDir\base.apk" $alignedApk

# 6. Generate Keystore & Sign APK
Write-Host "6. Signing APK with apksigner..."
$keystore = "C:\Users\Administrator\e-Kashir\mobile\ekashir-release.keystore"
if (-not (Test-Path $keystore)) {
    & "$jdkBin\keytool.exe" -genkeypair -v -keystore $keystore -alias rideledger -keyalg RSA -keysize 2048 -validity 10000 -storepass "rideledger2026" -keypass "rideledger2026" -dname "CN=RideLedger, OU=Finance, O=Ethiopian Transport, L=Addis Ababa, C=ET"
}

$signedApk = "C:\Users\Administrator\e-Kashir\mobile\ekashir-release-signed.apk"
Copy-Item $alignedApk -Destination $signedApk -Force
& "$buildTools\apksigner.bat" sign --ks $keystore --ks-pass pass:rideledger2026 --key-pass pass:rideledger2026 --out $signedApk $alignedApk

Write-Host "7. Verifying APK signature..."
& "$buildTools\apksigner.bat" verify -v $signedApk

Write-Host " SUCCESS: Release Signed APK generated at: $signedApk" -ForegroundColor Green
Get-Item $signedApk | Select-Object Name, Length, LastWriteTime

param([string]$Sdk = "$env:LOCALAPPDATA\Android\Sdk")
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

function Invoke-Checked([string]$Tool, [string[]]$Arguments) {
    & $Tool @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Tool saiu com código $LASTEXITCODE." }
}

$platform = Join-Path $Sdk 'platforms\android-34\android.jar'
$tools = Join-Path $Sdk 'build-tools\34.0.0'
if (-not (Test-Path -LiteralPath $platform) -or -not (Test-Path -LiteralPath "$tools\aapt2.exe")) {
    throw 'Instale Android SDK Platform 34 e Build Tools 34.0.0 ou informe -Sdk.'
}
$work = Join-Path $PSScriptRoot 'build'
$classes = Join-Path $work 'classes'
$dex = Join-Path $work 'dex'
$generated = Join-Path $work 'generated'
$tests = Join-Path $work 'test'
New-Item -ItemType Directory -Force $classes, $dex, $generated, $tests | Out-Null
Invoke-Checked 'javac' @('-J-Xmx96m', '-encoding', 'UTF-8', '-d', $tests, 'src/br/com/meta/Rules.java', 'tests/RulesTest.java')
Invoke-Checked 'java' @('-Xmx64m', '-cp', $tests, 'br.com.meta.RulesTest')

$compiled = Join-Path $work 'res.zip'
$unsigned = Join-Path $work 'unsigned.apk'
$aligned = Join-Path $work 'aligned.apk'
$apk = Join-Path $PSScriptRoot 'Meta.apk'
Invoke-Checked "$tools\aapt2.exe" @('compile', '--dir', 'res', '-o', $compiled)
Invoke-Checked "$tools\aapt2.exe" @('link', '-I', $platform, '--manifest', 'AndroidManifest.xml', '--java', $generated, '-o', $unsigned, $compiled)
$sources = @(Get-ChildItem 'src', $generated -Filter '*.java' -Recurse | ForEach-Object FullName)
Invoke-Checked 'javac' (@('-J-Xmx128m', '-encoding', 'UTF-8', '--release', '8', '-classpath', $platform, '-d', $classes) + $sources)
$classFiles = @(Get-ChildItem $classes -Filter '*.class' -Recurse | ForEach-Object FullName)
Invoke-Checked 'java' (@('-Xmx192m', '-cp', "$tools\lib\d8.jar", 'com.android.tools.r8.D8',
        '--release', '--min-api', '26', '--lib', $platform, '--output', $dex) + $classFiles)
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::Open($unsigned, [IO.Compression.ZipArchiveMode]::Update)
try {
    [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, "$dex\classes.dex", 'classes.dex') | Out-Null
} finally { $zip.Dispose() }
Invoke-Checked "$tools\zipalign.exe" @('-f', '-p', '4', $unsigned, $aligned)

$key = Join-Path $work 'meta-debug.jks'
if (-not (Test-Path -LiteralPath $key)) {
    Invoke-Checked 'keytool' @('-J-Xmx96m', '-genkeypair', '-keystore', $key, '-storepass', 'android',
        '-alias', 'meta-debug', '-keypass', 'android', '-keyalg', 'RSA', '-keysize', '2048',
        '-validity', '10000', '-dname', 'CN=Meta Debug')
}
Invoke-Checked 'java' @('-Xmx96m', '-jar', "$tools\lib\apksigner.jar", 'sign', '--ks', $key,
    '--ks-pass', 'pass:android', '--key-pass', 'pass:android', '--v4-signing-enabled', 'false', '--out', $apk, $aligned)
Invoke-Checked 'java' @('-Xmx96m', '-jar', "$tools\lib\apksigner.jar", 'verify', '--verbose', $apk)
Get-Item -LiteralPath $apk | Select-Object FullName, Length

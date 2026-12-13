#requires -Version 5.1
<#
.SYNOPSIS
    Create the RiPick release keystore once, and write android\keystore.properties.

.DESCRIPTION
    Generates android\keystore\ripick-release.jks (git-ignored) plus
    android\keystore.properties (git-ignored) with the four keys consumed by
    android\app\build.gradle: storeFile / storePassword / keyAlias / keyPassword.

    The key is the upgrade identity of the app: every future release APK must be
    signed with this same keystore, otherwise Android rejects the update with
    INSTALL_FAILED_UPDATE_INCOMPATIBLE. This script therefore refuses to
    overwrite an existing keystore unless -Force is passed explicitly (and even
    then the old one is kept as a timestamped .bak next to it).

.PARAMETER StorePassword
    Keystore password. Omit to be prompted (recommended: avoids shell history).
.PARAMETER KeyPassword
    Key password. Defaults to StorePassword (PKCS12 keystores use one password).
.PARAMETER KeyAlias
    Alias of the signing key. Default: ripick.
.PARAMETER Force
    Replace an existing keystore after backing it up. You almost never want this.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File scripts\make-release-keystore.ps1
    (prompts for the password twice)

.EXAMPLE
    .\scripts\make-release-keystore.ps1 -StorePassword 'choose-a-strong-one'
#>
[CmdletBinding()]
param(
    [string]$StorePassword,
    [string]$KeyPassword,
    [string]$KeyAlias = 'ripick',
    [string]$DistinguishedName = 'CN=RiPick, OU=Android, O=RiPick, L=Istanbul, ST=Istanbul, C=TR',
    [int]$ValidityDays = 36500,
    [switch]$Force
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

$repoRoot = Split-Path -Parent $PSScriptRoot
$androidDir = Join-Path $repoRoot 'android'
$keystoreDir = Join-Path $androidDir 'keystore'
$keystorePath = Join-Path $keystoreDir 'ripick-release.jks'
$propertiesPath = Join-Path $androidDir 'keystore.properties'
$relativeStorePath = 'keystore/ripick-release.jks'

function Resolve-Keytool {
    $candidates = @()
    if ($env:JAVA_HOME) {
        $candidates += (Join-Path $env:JAVA_HOME 'bin\keytool.exe')
        $candidates += (Join-Path $env:JAVA_HOME 'bin\keytool')
    }
    $candidates += 'D:\Software\Java\jdk-18.0.2.1\bin\keytool.exe'
    $candidates += 'D:\Software\Java\jdk-17\bin\keytool.exe'
    foreach ($candidate in $candidates) {
        if (Test-Path $candidate) { return $candidate }
    }
    $command = Get-Command keytool -ErrorAction SilentlyContinue
    if ($command) { return $command.Source }
    throw 'keytool not found. Set JAVA_HOME to a JDK 17+ installation or add its bin\ folder to PATH.'
}

function Read-Password([string]$Prompt) {
    $secure = Read-Host -Prompt $Prompt -AsSecureString
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try {
        return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
    }
    finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
    }
}

Write-Host 'RiPick release keystore' -ForegroundColor Cyan
Write-Host "  keystore : $keystorePath"
Write-Host "  alias    : $KeyAlias"

if ((Test-Path $keystorePath) -and -not $Force) {
    throw @"
A release keystore already exists at:
  $keystorePath
Refusing to overwrite it: a new key would break upgrades of every installed APK
(INSTALL_FAILED_UPDATE_INCOMPATIBLE). Reuse the existing keystore, or pass -Force
if you really want a new one (the old file is kept as a .bak).
"@
}

if (-not $StorePassword) {
    $first = Read-Password 'Keystore password'
    $second = Read-Password 'Repeat keystore password'
    if ($first -ne $second) { throw 'Passwords do not match.' }
    $StorePassword = $first
}
if (-not $StorePassword -or $StorePassword.Length -lt 6) {
    throw 'Keystore password must be at least 6 characters.'
}
if (-not $KeyPassword) { $KeyPassword = $StorePassword }
if ($KeyPassword.Length -lt 6) {
    throw 'Key password must be at least 6 characters.'
}
if ($StorePassword -match '[\r\n]' -or $KeyPassword -match '[\r\n]') {
    throw 'Passwords must not contain line breaks.'
}
if ($StorePassword -match '\\') {
    throw 'Password must not contain a backslash (Java .properties escaping).'
}
if ($StorePassword -match '=' -or $StorePassword -match ':') {
    throw 'Password must not contain "=" or ":" (Java .properties syntax).'
}

New-Item -ItemType Directory -Force -Path $keystoreDir | Out-Null

if (Test-Path $keystorePath) {
    $stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
    $backup = "$keystorePath.bak-$stamp"
    Move-Item -LiteralPath $keystorePath -Destination $backup
    Write-Warning "Existing keystore moved to $backup"
    if (Test-Path $propertiesPath) {
        Copy-Item -LiteralPath $propertiesPath -Destination "$propertiesPath.bak-$stamp"
    }
}

$keytool = Resolve-Keytool
$keytoolArgs = @(
    '-genkeypair',
    '-keystore', $keystorePath,
    '-storetype', 'PKCS12',
    '-storepass', $StorePassword,
    '-keypass', $KeyPassword,
    '-alias', $KeyAlias,
    '-keyalg', 'RSA',
    '-keysize', '2048',
    '-validity', "$ValidityDays",
    '-dname', $DistinguishedName
)
& $keytool @keytoolArgs
if ($LASTEXITCODE -ne 0) {
    throw "keytool failed with exit code $LASTEXITCODE"
}

$properties = @(
    '# RiPick release signing credentials - LOCAL ONLY, git-ignored.',
    '# Generated by scripts/make-release-keystore.ps1. Back this file AND the',
    '# .jks up somewhere safe: losing them means installed users can never be',
    '# upgraded (Android requires the same signing key).',
    "storeFile=$relativeStorePath",
    "storePassword=$StorePassword",
    "keyAlias=$KeyAlias",
    "keyPassword=$KeyPassword"
)
$tempProperties = "$propertiesPath.tmp"
Set-Content -LiteralPath $tempProperties -Value $properties -Encoding UTF8
Move-Item -LiteralPath $tempProperties -Destination $propertiesPath -Force

# Best effort: restrict the credentials file to the current user.
try {
    icacls $propertiesPath /inheritance:r /grant:r "$($env:USERNAME):(R,W)" | Out-Null
    icacls $keystorePath /inheritance:r /grant:r "$($env:USERNAME):(R,W)" | Out-Null
}
catch {
    Write-Warning "Could not tighten ACLs on the signing files: $($_.Exception.Message)"
}

# Show the certificate fingerprint (public information, useful for release notes).
$listOutput = & $keytool -list -v -keystore $keystorePath -storepass $StorePassword -alias $KeyAlias 2>&1
$fingerprint = ($listOutput | Select-String -Pattern 'SHA256:' | Select-Object -First 1)
Write-Host ''
Write-Host 'Release keystore ready.' -ForegroundColor Green
Write-Host "  $keystorePath"
Write-Host "  $propertiesPath"
if ($fingerprint) { Write-Host "  $($fingerprint.Line.Trim())" }
Write-Host ''
Write-Host 'Next: cd android && .\gradlew.bat assembleRelease'
Write-Host 'Keep the .jks and keystore.properties backed up. Do not commit them.'

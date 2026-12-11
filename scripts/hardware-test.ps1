# SPDX-License-Identifier: Apache-2.0
# Run from a clean checkout, or save this script locally and use -Clone.
[CmdletBinding()]
param(
    [string]$TargetHost,
    [ValidateRange(1,65535)][int]$Port = 5555,
    [Parameter(Mandatory=$true)][ValidateNotNullOrEmpty()][string]$ExpectedModel,
    [string]$KeyDirectory = (Join-Path $env:LOCALAPPDATA 'TouchbudLegacyAdb\hardware-keys'),
    [switch]$GenerateKey,
    [switch]$AllowKeyOffer,
    [switch]$Clone,
    [switch]$InstallPrerequisites,
    [string]$Workspace = (Join-Path $env:LOCALAPPDATA 'TouchbudLegacyAdb\source'),
    [ValidateRange(1,50)][int[]]$SizesMiB = @(1,10,50),
    [ValidateRange(1,1000)][int]$Iterations = 100,
    [ValidateSet(512,1024,2048,4096)][int]$LegacyFrameLimit = 1024,
    [ValidateRange(1,45)][int]$TransferTimeoutMinutes = 10
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

function Require-Tool([string]$Name, [string]$Hint) {
    $cmd = Get-Command $Name -ErrorAction SilentlyContinue
    if (-not $cmd) { throw "$Name is missing. $Hint" }
    return $cmd.Source
}
# Installation is opt-in. WinGet validates package manifests and installer hashes.
if ($InstallPrerequisites) {
    $winget = Require-Tool 'winget' 'Install or update Microsoft App Installer first.'
    $packages = @(
        @{ Command = 'git'; Id = 'Git.Git' },
        @{ Command = 'javac'; Id = 'Microsoft.OpenJDK.17' },
        @{ Command = 'mvn'; Id = 'Apache.Maven' }
    )
    foreach ($package in $packages) {
        if (-not (Get-Command $package.Command -ErrorAction SilentlyContinue)) {
            Write-Host "Installing missing prerequisite: $($package.Id)"
            & $winget install --id $package.Id --exact --source winget
            if ($LASTEXITCODE -ne 0) {
                throw "WinGet could not install $($package.Id). Install the tool from its official site and retry."
            }
            $env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' +
                        [Environment]::GetEnvironmentVariable('Path', 'User') + ';' + $env:Path
            if (-not $env:JAVA_HOME) {
                $home = [Environment]::GetEnvironmentVariable('JAVA_HOME', 'User')
                if (-not $home) { $home = [Environment]::GetEnvironmentVariable('JAVA_HOME', 'Machine') }
                if ($home) { $env:JAVA_HOME = $home }
            }
        }
    }
}
$git = Require-Tool 'git' 'Install Git for Windows and reopen PowerShell.'
$java = Require-Tool 'java' 'Install a JDK 17+ and set JAVA_HOME / PATH.'
$javac = Require-Tool 'javac' 'A JDK (not just a runtime) is required.'
$mvn = Require-Tool 'mvn' 'Install Apache Maven 3.9+ and add its bin directory to PATH.'
if ($SizesMiB.Count -gt 10) { throw 'At most ten file sizes may be tested in one run.' }

if (-not $TargetHost) {
    $adb = Require-Tool 'adb' 'Pass -TargetHost explicitly, or install Android platform-tools.'
    $lines = @(& $adb devices)
    if ($LASTEXITCODE -ne 0) { throw 'adb devices failed.' }
    $targets = @($lines | ForEach-Object {
        if ($_ -match '^((?:\d{1,3}\.){3}\d{1,3}):(\d+)\s+device\s*$') {
            [PSCustomObject]@{ Host = $Matches[1]; Port = [int]$Matches[2] }
        }
    })
    if ($targets.Count -ne 1) {
        throw 'Exactly one already-authorized IPv4 TCP ADB device is required for automatic selection. Otherwise specify -TargetHost and -Port.'
    }
    $TargetHost = $targets[0].Host
    $Port = $targets[0].Port
}
$ip = $null
if (-not [System.Net.IPAddress]::TryParse($TargetHost, [ref]$ip) -or
    $ip.AddressFamily -ne [System.Net.Sockets.AddressFamily]::InterNetwork -or
    $TargetHost -notmatch '^(\d{1,3}\.){3}\d{1,3}$') {
    throw 'Specify a literal IPv4 address on your authorized local network.'
}
# Do not scan networks or connect to a public address.
$b = $ip.GetAddressBytes()
if (-not ($b[0] -eq 10 -or ($b[0] -eq 172 -and $b[1] -ge 16 -and $b[1] -le 31) -or
    ($b[0] -eq 192 -and $b[1] -eq 168) -or $b[0] -eq 127)) {
    throw 'Only private RFC1918 or loopback IPv4 addresses are accepted.'
}
if ($Clone) {
    if (Test-Path -LiteralPath $Workspace) { throw 'Workspace already exists. Choose a new -Workspace, or run the checked-out script without -Clone.' }
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $Workspace) | Out-Null
    & $git clone --branch main --single-branch https://github.com/byebird/touchbud-legacy-adb.git $Workspace
    if ($LASTEXITCODE -ne 0) { throw 'Clone failed.' }
    $root = $Workspace
} else {
    $root = Split-Path -Parent $PSScriptRoot
}
Push-Location -LiteralPath $root
try {
    if (-not (Test-Path -LiteralPath 'pom.xml')) { throw 'Not in a source checkout. Use -Clone for a standalone script.' }
    $dirty = @(& $git status --porcelain --untracked-files=all)
    if ($LASTEXITCODE -ne 0) { throw 'Git status failed.' }
    if ($dirty.Count -gt 0) { throw 'Checkout must be clean to record exact tested source provenance.' }
    $commit = (& $git rev-parse HEAD).Trim()
    if ($LASTEXITCODE -ne 0 -or $commit -notmatch '^[0-9a-f]{40,64}$') { throw 'Cannot determine Git revision.' }
    $keyPath = [System.IO.Path]::GetFullPath($KeyDirectory)
    $checkoutPath = [System.IO.Path]::GetFullPath((Get-Location).Path)
    if ($keyPath.StartsWith($checkoutPath + [System.IO.Path]::DirectorySeparatorChar,
            [System.StringComparison]::OrdinalIgnoreCase) -or $keyPath -eq $checkoutPath) {
        throw 'ADB keys must be stored outside the Git checkout.'
    }
    $keyExists = (Test-Path -LiteralPath (Join-Path $keyPath 'adbkey')) -and
                 (Test-Path -LiteralPath (Join-Path $keyPath 'adbkey.pub'))
    if (-not $keyExists -and -not $GenerateKey) {
        throw 'Supply an authorized dadb key directory or use -GenerateKey -AllowKeyOffer for first-time approval.'
    }

    Write-Host "Building and running loopback CI tests for commit $commit"
    & $mvn -B verify 'org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath' '-Dmdep.outputFile=target/hardware-classpath.txt' '-DincludeScope=test'
    if ($LASTEXITCODE -ne 0) { throw 'Maven verification failed; physical test not started.' }
    $dependencyPath = (Get-Content -LiteralPath 'target/hardware-classpath.txt' -Raw).Trim()
    $cp = "target/classes;target/test-classes;$dependencyPath"
    $stamp = [DateTime]::UtcNow.ToString('yyyyMMddTHHmmssfffZ')
    $report = Join-Path (Get-Location).Path "target/hardware-report-$stamp.md"
    $offerFlag = $AllowKeyOffer.IsPresent.ToString().ToLowerInvariant()
    $generateFlag = $GenerateKey.IsPresent.ToString().ToLowerInvariant()
    $sizeString = $SizesMiB -join ','
    Write-Host 'Starting explicit target qualification. Approve an ADB prompt only if expected.'
    # Windows PowerShell may wrap native stderr as ErrorRecord objects.
    # Preserve the Java diagnostic and exit code rather than terminating on stderr.
    $previousPreference = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        & $java -cp $cp io.touchbud.legacyadb.HardwareQualification $TargetHost $Port $keyPath $ExpectedModel $offerFlag $generateFlag $sizeString $Iterations $commit $report $LegacyFrameLimit $TransferTimeoutMinutes 2>&1 | ForEach-Object { $_.ToString() }
        $result = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $previousPreference
    }
    Write-Host "Local report: $report"
    if ($result -ne 0) { throw "Hardware qualification failed (exit $result). Inspect the local report." }
    Write-Host 'Hardware qualification passed. Review the report before committing or sharing.'
} finally {
    Pop-Location
}

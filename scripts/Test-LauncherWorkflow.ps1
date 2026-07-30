[CmdletBinding()]
param()

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$ProjectRoot = Split-Path -Parent (
    Split-Path -Parent $MyInvocation.MyCommand.Path)
$StartBatch = Join-Path $ProjectRoot 'start.bat'
$StartScript = Join-Path $ProjectRoot 'Start-Annihilation.ps1'
$VerifyBatch = Join-Path $ProjectRoot 'verify.bat'
$VerifyScript = Join-Path $ProjectRoot 'Verify-Annihilation.ps1'
$InstallBatch = Join-Path $ProjectRoot 'install-plugin.bat'
$InstallScript = Join-Path $ProjectRoot 'Install-Annihilation.ps1'
$WorldEditConfig = Join-Path $ProjectRoot `
    'server-config\WorldEdit\config.yml'
$PowerShellScripts = @(
    $StartScript,
    $VerifyScript,
    $InstallScript,
    (Join-Path $ProjectRoot 'scripts\DeploymentTools.ps1'),
    $MyInvocation.MyCommand.Path
)

function Assert-True {
    param(
        [Parameter(Mandatory)][bool] $Condition,
        [Parameter(Mandatory)][string] $Message
    )
    if (-not $Condition) {
        throw $Message
    }
}

foreach ($path in @(
        $StartBatch,
        $StartScript,
        $VerifyBatch,
        $VerifyScript,
        $InstallBatch,
        $InstallScript,
        $WorldEditConfig)) {
    Assert-True -Condition (
        Test-Path -LiteralPath $path -PathType Leaf) `
        -Message "Required workflow file is missing: $path"
}

foreach ($path in $PowerShellScripts) {
    $tokens = $null
    $errors = $null
    [System.Management.Automation.Language.Parser]::ParseFile(
        $path,
        [ref] $tokens,
        [ref] $errors) | Out-Null
    $errorText = @($errors | ForEach-Object { $_.Message }) -join '; '
    Assert-True -Condition ($errors.Count -eq 0) `
        -Message "PowerShell syntax errors in $path`: $errorText"
}

$batchText = Get-Content -LiteralPath $StartBatch -Raw
Assert-True -Condition ($batchText -match '(?im)^@echo off\s*$') `
    -Message 'start.bat must use @echo off.'
Assert-True -Condition ($batchText -match '(?im)^setlocal\s*$') `
    -Message 'start.bat must use setlocal.'
Assert-True -Condition ($batchText -match '(?i)%~dp0') `
    -Message 'start.bat must resolve paths from %~dp0.'
Assert-True -Condition (
    $batchText -notmatch '(?i)gradle|verify|install-plugin|npm|test\.bat') `
    -Message 'start.bat must not call build, verification, installation, or test tools.'

$startText = Get-Content -LiteralPath $StartScript -Raw
$forbiddenRuntimePatterns = @(
    '(?i)gradlew',
    '(?i)gradle\.bat',
    '(?i)npm\.cmd',
    '(?i)npm\s+(ci|test|install|run)',
    '(?i)Invoke-WebRequest',
    '(?i)build\\libs',
    '(?i)verified-runtime\.json',
    '(?i)Verify-Annihilation',
    '(?i)Install-Annihilation'
)
foreach ($pattern in $forbiddenRuntimePatterns) {
    Assert-True -Condition ($startText -notmatch $pattern) `
        -Message "Runtime launcher contains prohibited development behavior: $pattern"
}

$verifyText = Get-Content -LiteralPath $VerifyScript -Raw
Assert-True -Condition (
    $verifyText -match "'clean'\s+'build'") `
    -Message 'Verification must execute a clean complete Gradle build.'
Assert-True -Condition (
    $verifyText -match "'test'") `
    -Message 'Verification must execute Discord tests.'
Assert-True -Condition (
    $verifyText.IndexOf("'test'") -lt
    $verifyText.IndexOf('Set-Content -LiteralPath $ManifestPath')) `
    -Message 'Verification manifest must be produced only after tests.'

$installText = Get-Content -LiteralPath $InstallScript -Raw
Assert-True -Condition (
    $installText -match 'verified-runtime\.json') `
    -Message 'Installation must require the verified manifest.'
Assert-True -Condition (
    $installText -match 'BackupDirectory') `
    -Message 'Installation must preserve rollback backups.'
Assert-True -Condition (
    $installText -notmatch '(?i)gradlew|npm\s+(ci|test)') `
    -Message 'Installation must not secretly build or test.'
Assert-True -Condition (
    $installText -match [regex]::Escape(
        'server-config\WorldEdit\config.yml')) `
    -Message 'Installation must deploy the tracked WorldEdit configuration.'

$worldEditText = Get-Content -LiteralPath $WorldEditConfig -Raw
Assert-True -Condition (
    $worldEditText -match
    '(?ms)^navigation-wand:\s*\r?\n\s+item:\s+-1\s*$') `
    -Message 'WorldEdit navigation compass must remain disabled for Nexus compass compatibility.'

$temporaryRoot = Join-Path ([System.IO.Path]::GetTempPath()) (
    'annihilation-launcher-test-' + [guid]::NewGuid().ToString('N'))
try {
    New-Item -ItemType Directory -Path (
        Join-Path $temporaryRoot 'plugins') -Force | Out-Null
    $output = & powershell.exe -NoLogo -NoProfile `
        -ExecutionPolicy Bypass -File $StartScript `
        -ServerRoot $temporaryRoot -ValidateOnly 2>&1 |
        Out-String
    $exitCode = $LASTEXITCODE
    Assert-True -Condition ($exitCode -ne 0) `
        -Message 'Runtime validation must fail when Paper is missing.'
    Assert-True -Condition (
        $output -match 'Paper server JAR is missing') `
        -Message "Missing Paper error was not explicit. Output: $output"
    Assert-True -Condition (
        $output -match 'coding deployment workflow') `
        -Message 'Missing runtime errors must direct the owner to the coding deployment workflow.'
} finally {
    if ([System.IO.Directory]::Exists($temporaryRoot)) {
        [System.IO.Directory]::Delete($temporaryRoot, $true)
    }
}

Write-Host 'Launcher workflow checks passed.'
exit 0

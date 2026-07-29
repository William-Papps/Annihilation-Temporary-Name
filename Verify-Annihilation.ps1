[CmdletBinding()]
param()

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
. (Join-Path $ProjectRoot 'scripts\DeploymentTools.ps1')

$GradleWrapper = Join-Path $ProjectRoot 'gradlew.bat'
$DiscordDirectory = Join-Path $ProjectRoot 'discord-bot'
$LauncherTest = Join-Path $ProjectRoot 'scripts\Test-LauncherWorkflow.ps1'
$ManifestPath = Join-Path $ProjectRoot 'build\verified-runtime.json'

try {
    Set-Location -LiteralPath $ProjectRoot
    Assert-RequiredFile -Path $GradleWrapper -Description 'Gradle wrapper'

    Write-DeploymentStep 'Compiling and testing the complete Java project'
    & $GradleWrapper 'clean' 'build' '--console=plain' '--warning-mode=all'
    if ($LASTEXITCODE -ne 0) {
        throw 'The clean Gradle build failed. No verified runtime manifest was produced.'
    }

    Write-DeploymentStep 'Installing and testing Discord bot dependencies'
    $npm = Get-Command 'npm.cmd' -ErrorAction SilentlyContinue
    if ($null -eq $npm) {
        throw 'npm.cmd is required to verify the Discord bot.'
    }
    & $npm.Source '--prefix' $DiscordDirectory 'ci' '--no-audit' '--no-fund'
    if ($LASTEXITCODE -ne 0) {
        throw 'Discord dependency installation failed.'
    }
    & $npm.Source '--prefix' $DiscordDirectory 'test'
    if ($LASTEXITCODE -ne 0) {
        throw 'Discord bot tests failed.'
    }

    Write-DeploymentStep 'Checking the startup and deployment workflow'
    & powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass `
        -File $LauncherTest
    if ($LASTEXITCODE -ne 0) {
        throw 'Launcher workflow checks failed.'
    }

    $gameJar = Get-SingleProductionJar `
        -Directory (Join-Path $ProjectRoot 'build\libs') `
        -Description 'AnnihilationPlugin'
    $bridgeJar = Get-SingleProductionJar `
        -Directory (Join-Path $ProjectRoot 'anticheat\anticheat-bridge\build\libs') `
        -Description 'AnnihilationAnticheat bridge'
    Assert-PluginJar -JarPath $gameJar `
        -ExpectedPluginName 'AnnihilationPlugin'
    Assert-PluginJar -JarPath $bridgeJar `
        -ExpectedPluginName 'AnnihilationAnticheat'

    $discordInputs = @(
        'discord-bot\package.json',
        'discord-bot\package-lock.json'
    ) + @(Get-ChildItem -LiteralPath (
        Join-Path $ProjectRoot 'discord-bot\src') -File -Recurse |
        ForEach-Object {
            Get-CompatibleRelativePath -Root $ProjectRoot `
                -Path $_.FullName
        }) + @(Get-ChildItem -LiteralPath (
        Join-Path $ProjectRoot 'discord-bot\test') -File -Recurse |
        ForEach-Object {
            Get-CompatibleRelativePath -Root $ProjectRoot `
                -Path $_.FullName
        })
    $launcherInputs = @(
        'start.bat',
        'Start-Annihilation.ps1',
        'verify.bat',
        'Verify-Annihilation.ps1',
        'install-plugin.bat',
        'Install-Annihilation.ps1',
        'scripts\DeploymentTools.ps1',
        'scripts\Test-LauncherWorkflow.ps1'
    )

    $gitCommit = (& git -C $ProjectRoot rev-parse HEAD).Trim()
    if ($LASTEXITCODE -ne 0) {
        $gitCommit = 'unavailable'
    }
    $manifest = [ordered]@{
        schema = 1
        verifiedAtUtc = [DateTime]::UtcNow.ToString('o')
        gitCommit = $gitCommit
        game = [ordered]@{
            source = Get-CompatibleRelativePath `
                -Root $ProjectRoot -Path $gameJar
            sha256 = Get-Sha256 -Path $gameJar
            bytes = (Get-Item -LiteralPath $gameJar).Length
            pluginName = 'AnnihilationPlugin'
        }
        anticheatBridge = [ordered]@{
            source = Get-CompatibleRelativePath `
                -Root $ProjectRoot -Path $bridgeJar
            sha256 = Get-Sha256 -Path $bridgeJar
            bytes = (Get-Item -LiteralPath $bridgeJar).Length
            pluginName = 'AnnihilationAnticheat'
        }
        discordSourceSha256 = Get-FileSetSha256 `
            -Root $ProjectRoot -RelativePaths $discordInputs
        launcherSourceSha256 = Get-FileSetSha256 `
            -Root $ProjectRoot -RelativePaths $launcherInputs
    }
    New-Item -ItemType Directory -Path (
        Split-Path -Parent $ManifestPath) -Force | Out-Null
    $manifest | ConvertTo-Json -Depth 5 |
        Set-Content -LiteralPath $ManifestPath -Encoding utf8

    Write-Host "`nVERIFICATION PASSED" -ForegroundColor Green
    Write-Host "Game JAR: $gameJar"
    Write-Host "Game SHA-256: $($manifest.game.sha256)"
    Write-Host "Anticheat bridge JAR: $bridgeJar"
    Write-Host "Bridge SHA-256: $($manifest.anticheatBridge.sha256)"
    Write-Host "Verified manifest: $ManifestPath"
    exit 0
} catch {
    Remove-Item -LiteralPath $ManifestPath -Force `
        -ErrorAction SilentlyContinue
    Write-Host "`nVERIFICATION FAILED: $($_.Exception.Message)" `
        -ForegroundColor Red
    exit 1
}

[CmdletBinding()]
param(
    [string] $ServerRoot
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
if ([string]::IsNullOrWhiteSpace($ServerRoot)) {
    $ServerRoot = Split-Path -Parent $ProjectRoot
}
$ServerRoot = [System.IO.Path]::GetFullPath($ServerRoot)
. (Join-Path $ProjectRoot 'scripts\DeploymentTools.ps1')

$ManifestPath = Join-Path $ProjectRoot 'build\verified-runtime.json'
$PluginsDirectory = Join-Path $ServerRoot 'plugins'
$CacheDirectory = Join-Path $ServerRoot 'cache\launcher'
$Timestamp = [DateTime]::UtcNow.ToString('yyyyMMdd-HHmmss')
$BackupDirectory = Join-Path $ServerRoot "backups\plugin-deployment\$Timestamp"
$GameTarget = Join-Path $PluginsDirectory 'AnnihilationPlugin.jar'
$BridgeTarget = Join-Path $PluginsDirectory 'AnnihilationAnticheat.jar'

$GrimFileName = 'grimac-bukkit-2.3.73.jar'
$GrimTarget = Join-Path $PluginsDirectory $GrimFileName
$OldCombatFileName = 'OldCombatMechanics-2.5.1.jar'
$OldCombatTarget = Join-Path $PluginsDirectory $OldCombatFileName
$KnockbackFileName = 'knockbacksync-bukkit-1.3.6-dev-b141.jar'
$KnockbackTarget = Join-Path $PluginsDirectory $KnockbackFileName
$WorldEditFileName = 'worldedit-bukkit-7.3.19.jar'
$WorldEditTarget = Join-Path $PluginsDirectory $WorldEditFileName

function Get-ManifestArtifact {
    param(
        [Parameter(Mandatory)] $Entry,
        [Parameter(Mandatory)][string] $Description
    )
    $source = [System.IO.Path]::GetFullPath(
        (Join-Path $ProjectRoot ([string] $Entry.source)))
    $projectResolved = [System.IO.Path]::GetFullPath(
        $ProjectRoot).TrimEnd('\')
    if (-not $source.StartsWith(
            "$projectResolved\",
            [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "$Description artifact escapes the project: $source"
    }
    Assert-RequiredFile -Path $source -Description "$Description artifact"
    if ((Get-Sha256 -Path $source) -ne
            ([string] $Entry.sha256).ToLowerInvariant()) {
        throw "$Description changed after verification. Run verify.bat again."
    }
    if ((Get-Item -LiteralPath $source).Length -ne [long] $Entry.bytes) {
        throw "$Description size changed after verification. Run verify.bat again."
    }
    Assert-PluginJar -JarPath $source `
        -ExpectedPluginName ([string] $Entry.pluginName)
    return $source
}

function Install-TrackedConfiguration {
    param(
        [Parameter(Mandatory)][string] $RelativeSource,
        [Parameter(Mandatory)][string] $Destination,
        [Parameter(Mandatory)][string] $Description
    )
    $source = Join-Path $ProjectRoot $RelativeSource
    Assert-RequiredFile -Path $source -Description $Description
    Copy-FileAtomically -Source $source -Destination $Destination `
        -BackupDirectory $BackupDirectory
    Write-Host "Installed $Description."
}

function Backup-ConfigurationOnce {
    param([Parameter(Mandatory)][string] $Path)
    if (Test-Path -LiteralPath $Path -PathType Leaf) {
        $relative = Get-CompatibleRelativePath `
            -Root $ServerRoot -Path $Path
        $backup = Join-Path $BackupDirectory $relative
        New-Item -ItemType Directory -Path (
            Split-Path -Parent $backup) -Force | Out-Null
        if (-not (Test-Path -LiteralPath $backup -PathType Leaf)) {
            Copy-Item -LiteralPath $Path -Destination $backup -Force
        }
    }
}

function Set-YamlScalar {
    param(
        [Parameter(Mandatory)][string] $Path,
        [Parameter(Mandatory)][string] $Pattern,
        [Parameter(Mandatory)][string] $Value,
        [Parameter(Mandatory)][string] $Description
    )
    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) {
        Write-Host "$Description will be enforced by the plugin; $Path does not exist yet." `
            -ForegroundColor Yellow
        return
    }
    $contents = [System.IO.File]::ReadAllText($Path)
    $matches = [regex]::Matches(
        $contents,
        $Pattern,
        [System.Text.RegularExpressions.RegexOptions]::Multiline)
    if ($matches.Count -ne 1) {
        throw "Expected exactly one $Description setting in $Path; found $($matches.Count)."
    }
    $updated = [regex]::Replace(
        $contents,
        $Pattern,
        ('${1}' + $Value),
        [System.Text.RegularExpressions.RegexOptions]::Multiline)
    if ($updated -ne $contents) {
        Backup-ConfigurationOnce -Path $Path
        [System.IO.File]::WriteAllText("$Path.new", $updated)
        Move-Item -LiteralPath "$Path.new" -Destination $Path -Force
    }
}

function Disable-VanillaAdvancements {
    param([Parameter(Mandatory)][string] $Path)
    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) {
        Write-Host "Vanilla advancements will be blocked by the plugin; $Path does not exist yet." `
            -ForegroundColor Yellow
        return
    }
    $lines = [System.Collections.Generic.List[string]]::new()
    Get-Content -LiteralPath $Path | ForEach-Object { $lines.Add($_) }
    $section = -1
    $disabled = -1
    for ($index = 0; $index -lt $lines.Count; $index++) {
        if ($lines[$index] -match '^advancements:\s*$') {
            $section = $index
            continue
        }
        if ($section -ge 0 -and $lines[$index] -match '^\S') {
            break
        }
        if ($section -ge 0 -and
                $lines[$index] -match '^  disabled:\s*$') {
            $disabled = $index
            break
        }
    }
    if ($disabled -lt 0) {
        throw "Could not find advancements.disabled in $Path."
    }
    $listStart = $disabled + 1
    while ($listStart -lt $lines.Count -and
            $lines[$listStart] -match '^  - ') {
        $lines.RemoveAt($listStart)
    }
    $lines.Insert($listStart, '  - minecraft')
    $updated = ($lines -join [Environment]::NewLine) +
            [Environment]::NewLine
    if ($updated -ne [System.IO.File]::ReadAllText($Path)) {
        Backup-ConfigurationOnce -Path $Path
        [System.IO.File]::WriteAllText("$Path.new", $updated)
        Move-Item -LiteralPath "$Path.new" -Destination $Path -Force
    }
}

function Install-EnvironmentPolicy {
    Write-DeploymentStep 'Installing server environment policy'
    $paperGlobal = Join-Path $ServerRoot 'config\paper-global.yml'
    $bukkit = Join-Path $ServerRoot 'bukkit.yml'
    $spigot = Join-Path $ServerRoot 'spigot.yml'
    Set-YamlScalar -Path $paperGlobal `
        -Pattern '^(\s{2}enable-nether:\s*).*$' -Value 'false' `
        -Description 'Paper misc.enable-nether'
    Set-YamlScalar -Path $bukkit `
        -Pattern '^(\s{2}allow-end:\s*).*$' -Value 'false' `
        -Description 'Bukkit settings.allow-end'
    foreach ($category in @(
        'monsters',
        'animals',
        'water-animals',
        'water-ambient',
        'water-underground-creature',
        'axolotls',
        'ambient')) {
        Set-YamlScalar -Path $bukkit `
            -Pattern "^(\s{2}$([regex]::Escape($category)):\s*).*$" `
            -Value '0' -Description "Bukkit spawn-limits.$category"
    }
    Disable-VanillaAdvancements -Path $spigot
}

function Register-DiscordCommands {
    $environment = Join-Path $ProjectRoot 'discord-bot\.env'
    if (-not (Test-Path -LiteralPath $environment -PathType Leaf)) {
        Write-Host 'Discord command registration skipped because discord-bot/.env is not configured.' `
            -ForegroundColor Yellow
        return
    }
    Get-Node18Command | Out-Null
    $npm = Get-Command 'npm.cmd' -ErrorAction SilentlyContinue
    if ($null -eq $npm) {
        throw 'npm.cmd is required to register the configured Discord commands.'
    }
    Assert-RequiredDirectory `
        -Path (Join-Path $ProjectRoot 'discord-bot\node_modules\discord.js') `
        -Description 'verified Discord dependencies'
    Write-DeploymentStep 'Registering verified Discord slash commands'
    & $npm.Source '--prefix' (Join-Path $ProjectRoot 'discord-bot') `
        'run' 'register'
    if ($LASTEXITCODE -ne 0) {
        throw 'Discord slash-command registration failed. No successful deployment was reported.'
    }
}

try {
    Set-Location -LiteralPath $ProjectRoot
    Assert-RequiredDirectory -Path $ServerRoot `
        -Description 'Paper server directory'
    Assert-RequiredFile -Path $ManifestPath `
        -Description 'verified runtime manifest'
    $manifest = Get-Content -LiteralPath $ManifestPath -Raw |
        ConvertFrom-Json
    if ([int] $manifest.schema -ne 1) {
        throw 'The verified runtime manifest schema is unsupported. Run verify.bat again.'
    }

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
    if ((Get-FileSetSha256 -Root $ProjectRoot `
            -RelativePaths $discordInputs) -ne
            ([string] $manifest.discordSourceSha256)) {
        throw 'Discord source changed after verification. Run verify.bat again.'
    }
    if ((Get-FileSetSha256 -Root $ProjectRoot `
            -RelativePaths $launcherInputs) -ne
            ([string] $manifest.launcherSourceSha256)) {
        throw 'Launcher source changed after verification. Run verify.bat again.'
    }

    $gameJar = Get-ManifestArtifact -Entry $manifest.game `
        -Description 'AnnihilationPlugin'
    $bridgeJar = Get-ManifestArtifact -Entry $manifest.anticheatBridge `
        -Description 'AnnihilationAnticheat bridge'

    New-Item -ItemType Directory -Path $PluginsDirectory -Force | Out-Null
    New-Item -ItemType Directory -Path $BackupDirectory -Force | Out-Null
    Write-DeploymentStep 'Installing verified project plugins'
    Copy-FileAtomically -Source $gameJar -Destination $GameTarget `
        -BackupDirectory $BackupDirectory
    Copy-FileAtomically -Source $bridgeJar -Destination $BridgeTarget `
        -BackupDirectory $BackupDirectory
    Remove-StalePluginCopies -PluginsDirectory $PluginsDirectory `
        -Patterns @('AnnihilationPlugin-*.jar') -Keep @($GameTarget) `
        -BackupDirectory $BackupDirectory
    Remove-StalePluginCopies -PluginsDirectory $PluginsDirectory `
        -Patterns @(
            'AnnihilationAnticheat-*.jar',
            'AnnihilationAnticheatBridge-*.jar') `
        -Keep @($BridgeTarget) -BackupDirectory $BackupDirectory

    Write-DeploymentStep 'Installing pinned runtime plugins'
    Install-PinnedPlugin -DisplayName 'GrimAC 2.3.73' `
        -FileName $GrimFileName `
        -DownloadUrl 'https://cdn.modrinth.com/data/LJNGWSvH/versions/1FIGlM6Q/grimac-bukkit-2.3.73.jar' `
        -Sha256 'a095331a8ba47286b27bdb9b51f0d35ae4a227632a2c50b25cedba85439f1810' `
        -Target $GrimTarget -ExpectedPluginName 'GrimAC' `
        -CacheDirectory $CacheDirectory -BackupDirectory $BackupDirectory
    Install-PinnedPlugin -DisplayName 'OldCombatMechanics 2.5.1' `
        -FileName $OldCombatFileName `
        -DownloadUrl 'https://hangar.papermc.io/api/v1/projects/kernitus/OldCombatMechanics/versions/2.5.1/PAPER/download' `
        -Sha256 '51cd75c0e51ace79e240bee066316f3e3c33a57b16b2b831c92963e3f00f9a9a' `
        -Target $OldCombatTarget -ExpectedPluginName 'OldCombatMechanics' `
        -CacheDirectory $CacheDirectory -BackupDirectory $BackupDirectory
    Install-PinnedPlugin -DisplayName 'KnockbackSync 1.3.6-dev-b141' `
        -FileName $KnockbackFileName `
        -DownloadUrl 'https://cdn.modrinth.com/data/wGTbjSTq/versions/LbfETql3/knockbacksync-bukkit-1.3.6-dev-b141.jar' `
        -Sha256 '022ab1edc79be5834035fb84cb83c7020e027d2338bea14d8cfaec12674486b9' `
        -Target $KnockbackTarget -ExpectedPluginName 'KnockbackSync' `
        -CacheDirectory $CacheDirectory -BackupDirectory $BackupDirectory
    Install-PinnedPlugin -DisplayName 'WorldEdit 7.3.19' `
        -FileName $WorldEditFileName `
        -DownloadUrl 'https://cdn.modrinth.com/data/1u6JkXh5/versions/2YDdVDmG/worldedit-bukkit-7.3.19.jar' `
        -Sha256 '639f7df29a4ec739885f19a101f497318ddc8e3da20473939908dff834e540df' `
        -Target $WorldEditTarget -ExpectedPluginName 'WorldEdit' `
        -CacheDirectory $CacheDirectory -BackupDirectory $BackupDirectory
    Remove-StalePluginCopies -PluginsDirectory $PluginsDirectory `
        -Patterns @('grimac*.jar', 'GrimAC*.jar') -Keep @($GrimTarget) `
        -BackupDirectory $BackupDirectory
    Remove-StalePluginCopies -PluginsDirectory $PluginsDirectory `
        -Patterns @('packetevents*.jar', 'PacketEvents*.jar') -Keep @() `
        -BackupDirectory $BackupDirectory
    Remove-StalePluginCopies -PluginsDirectory $PluginsDirectory `
        -Patterns @('OldCombatMechanics.jar', 'OldCombatMechanics-*.jar') `
        -Keep @($OldCombatTarget) -BackupDirectory $BackupDirectory
    Remove-StalePluginCopies -PluginsDirectory $PluginsDirectory `
        -Patterns @(
            'KnockbackSync.jar',
            'KnockbackSync-*.jar',
            'knockbacksync-*.jar') `
        -Keep @($KnockbackTarget) -BackupDirectory $BackupDirectory
    Remove-StalePluginCopies -PluginsDirectory $PluginsDirectory `
        -Patterns @(
            'WorldEdit.jar',
            'WorldEdit-*.jar',
            'worldedit-bukkit-*.jar') `
        -Keep @($WorldEditTarget) -BackupDirectory $BackupDirectory

    Install-TrackedConfiguration `
        -RelativeSource 'server-config\OldCombatMechanics\config.yml' `
        -Destination (Join-Path $PluginsDirectory `
            'OldCombatMechanics\config.yml') `
        -Description 'OldCombatMechanics configuration'
    Install-TrackedConfiguration `
        -RelativeSource 'server-config\KnockbackSync\config.yml' `
        -Destination (Join-Path $PluginsDirectory `
            'KnockbackSync\config.yml') `
        -Description 'KnockbackSync configuration'
    Install-TrackedConfiguration `
        -RelativeSource 'server-config\WorldEdit\config.yml' `
        -Destination (Join-Path $PluginsDirectory `
            'WorldEdit\config.yml') `
        -Description 'WorldEdit configuration'
    Install-TrackedConfiguration `
        -RelativeSource 'server-config\server-icon.png' `
        -Destination (Join-Path $ServerRoot 'server-icon.png') `
        -Description '64x64 server icon'
    Assert-MinecraftServerIcon -Path (
        Join-Path $ServerRoot 'server-icon.png')
    Install-EnvironmentPolicy

    Write-DeploymentStep 'Installing the runtime-only launcher'
    Copy-FileAtomically -Source (
        Join-Path $ProjectRoot 'start.bat') `
        -Destination (Join-Path $ServerRoot 'start.bat') `
        -BackupDirectory $BackupDirectory
    Copy-FileAtomically -Source (
        Join-Path $ProjectRoot 'Start-Annihilation.ps1') `
        -Destination (Join-Path $ServerRoot 'Start-Annihilation.ps1') `
        -BackupDirectory $BackupDirectory
    Register-DiscordCommands

    Write-DeploymentStep 'Validating the installed runtime'
    & powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass `
        -File (Join-Path $ProjectRoot 'Start-Annihilation.ps1') `
        -ServerRoot $ServerRoot -ValidateOnly
    if ($LASTEXITCODE -ne 0) {
        throw 'Installed runtime validation failed. Review the error above and the deployment backup.'
    }

    Write-Host "`nINSTALLATION PASSED" -ForegroundColor Green
    Write-Host "Game plugin: $GameTarget"
    Write-Host "Anticheat bridge: $BridgeTarget"
    Write-Host "Rollback backup: $BackupDirectory"
    Write-Host 'The running Paper process, if any, remains unchanged until its next clean restart.'
    exit 0
} catch {
    Write-Host "`nINSTALLATION FAILED: $($_.Exception.Message)" `
        -ForegroundColor Red
    exit 1
}

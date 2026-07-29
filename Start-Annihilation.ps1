[CmdletBinding()]
param(
    [switch] $DeployOnly
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$PluginProject = Split-Path -Parent $MyInvocation.MyCommand.Path
$ServerRoot = Split-Path -Parent $PluginProject
$AnticheatProject = Join-Path $PluginProject 'anticheat'
$PluginsDirectory = Join-Path $ServerRoot 'plugins'
$CacheDirectory = Join-Path $ServerRoot 'cache\launcher'
$PendingWorldReplacementDirectory = Join-Path $ServerRoot 'pending-world-replacements'
$PaperJar = Join-Path $ServerRoot 'paper.jar'
$EulaFile = Join-Path $ServerRoot 'eula.txt'
$ServerIconSource = Join-Path $PluginProject 'server-config\server-icon.png'
$ServerIconTarget = Join-Path $ServerRoot 'server-icon.png'
$DiscordBotDirectory = Join-Path $PluginProject 'discord-bot'
$DiscordBotEntryPoint = Join-Path $DiscordBotDirectory 'src\index.js'
$DiscordBotEnvironment = Join-Path $DiscordBotDirectory '.env'
$script:DiscordNodeCommand = $null
$GrimVersion = '2.3.73'
$GrimFileName = 'grimac-bukkit-2.3.73.jar'
$GrimDownloadUrl = 'https://cdn.modrinth.com/data/LJNGWSvH/versions/1FIGlM6Q/grimac-bukkit-2.3.73.jar'
$GrimSha256 = 'a095331a8ba47286b27bdb9b51f0d35ae4a227632a2c50b25cedba85439f1810'
$GrimTarget = Join-Path $PluginsDirectory $GrimFileName
$OldCombatMechanicsVersion = '2.5.1'
$OldCombatMechanicsFileName = 'OldCombatMechanics-2.5.1.jar'
$OldCombatMechanicsDownloadUrl = 'https://hangar.papermc.io/api/v1/projects/kernitus/OldCombatMechanics/versions/2.5.1/PAPER/download'
$OldCombatMechanicsSha256 = '51cd75c0e51ace79e240bee066316f3e3c33a57b16b2b831c92963e3f00f9a9a'
$OldCombatMechanicsTarget = Join-Path $PluginsDirectory $OldCombatMechanicsFileName
$OldCombatMechanicsConfigSource = Join-Path $PluginProject 'server-config\OldCombatMechanics\config.yml'
$OldCombatMechanicsConfigTarget = Join-Path $PluginsDirectory 'OldCombatMechanics\config.yml'
$KnockbackSyncVersion = '1.3.6-dev-b141'
$KnockbackSyncFileName = 'knockbacksync-bukkit-1.3.6-dev-b141.jar'
$KnockbackSyncDownloadUrl = 'https://cdn.modrinth.com/data/wGTbjSTq/versions/LbfETql3/knockbacksync-bukkit-1.3.6-dev-b141.jar'
$KnockbackSyncSha256 = '022ab1edc79be5834035fb84cb83c7020e027d2338bea14d8cfaec12674486b9'
$KnockbackSyncTarget = Join-Path $PluginsDirectory $KnockbackSyncFileName
$KnockbackSyncConfigSource = Join-Path $PluginProject 'server-config\KnockbackSync\config.yml'
$KnockbackSyncConfigTarget = Join-Path $PluginsDirectory 'KnockbackSync\config.yml'
$WorldEditVersion = '7.3.19'
$WorldEditFileName = 'worldedit-bukkit-7.3.19.jar'
$WorldEditDownloadUrl = 'https://cdn.modrinth.com/data/1u6JkXh5/versions/2YDdVDmG/worldedit-bukkit-7.3.19.jar'
$WorldEditSha256 = '639f7df29a4ec739885f19a101f497318ddc8e3da20473939908dff834e540df'
$WorldEditTarget = Join-Path $PluginsDirectory $WorldEditFileName

function Write-Step {
    param([string] $Message)
    Write-Host "`n==> $Message" -ForegroundColor Cyan
}

function Assert-Directory {
    param([string] $Path, [string] $Description)
    if (-not (Test-Path -LiteralPath $Path -PathType Container)) {
        throw "$Description was not found: $Path"
    }
}

function Get-JavaCommand {
    $command = Get-Command 'java.exe' -ErrorAction SilentlyContinue
    if ($null -eq $command) {
        throw 'Java was not found. Install a 64-bit Java 21 JDK and ensure java.exe is on PATH.'
    }

    $startInfo = [System.Diagnostics.ProcessStartInfo]::new()
    $startInfo.FileName = $command.Source
    $startInfo.Arguments = '-version'
    $startInfo.UseShellExecute = $false
    $startInfo.RedirectStandardOutput = $true
    $startInfo.RedirectStandardError = $true
    $process = [System.Diagnostics.Process]::Start($startInfo)
    $versionText = $process.StandardError.ReadToEnd() + $process.StandardOutput.ReadToEnd()
    $process.WaitForExit()
    if ($process.ExitCode -ne 0 -or $versionText -notmatch 'version\s+"(?<major>\d+)') {
        throw "Could not determine the Java version from: $versionText"
    }
    if ([int] $Matches.major -ne 21) {
        throw "Paper 1.21.11 requires Java 21. Found Java $($Matches.major) at $($command.Source)."
    }
    Write-Host "Java 21: $($command.Source)"
    return $command.Source
}

function Get-GradleCommand {
    $installed = Get-Command 'gradle.bat' -ErrorAction SilentlyContinue
    if ($null -ne $installed) {
        return $installed.Source
    }

    $wrapper = Join-Path $PluginProject 'gradlew.bat'
    if (Test-Path -LiteralPath $wrapper -PathType Leaf) {
        return $wrapper
    }
    throw 'Gradle was not found and the bundled Gradle wrapper is unavailable.'
}

function Invoke-ProjectBuild {
    param([string] $Gradle, [string] $Project, [string] $DisplayName)

    Write-Step "Building and testing $DisplayName"
    & $Gradle '--project-dir' $Project 'build' '--console=plain' '--warning-mode=all'
    if ($LASTEXITCODE -ne 0) {
        throw "$DisplayName did not build successfully. The server was not started."
    }
}

function Get-BinaryJar {
    param([string] $Directory, [string] $Description)

    $jars = @(Get-ChildItem -LiteralPath $Directory -File -Filter '*.jar' |
        Where-Object { $_.Name -notmatch '(?i)-(sources|javadoc)\.jar$' } |
        Sort-Object LastWriteTimeUtc -Descending)
    if ($jars.Count -eq 0) {
        throw "No binary $Description jar was produced in $Directory."
    }
    return $jars[0].FullName
}

function Assert-PluginJar {
    param([string] $JarPath, [string] $ExpectedPluginName)

    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $archive = [System.IO.Compression.ZipFile]::OpenRead($JarPath)
    try {
        $entry = $archive.GetEntry('plugin.yml')
        if ($null -eq $entry) {
            throw "$JarPath does not contain plugin.yml."
        }
        $reader = [System.IO.StreamReader]::new($entry.Open())
        try {
            $descriptor = $reader.ReadToEnd()
        } finally {
            $reader.Dispose()
        }
        if ($descriptor -notmatch "(?m)^name:\s*['`"]?$([regex]::Escape($ExpectedPluginName))['`"]?\s*$") {
            throw "$JarPath is not the expected $ExpectedPluginName plugin."
        }
    } finally {
        $archive.Dispose()
    }
}

function Copy-Atomically {
    param([string] $Source, [string] $Destination)

    $temporary = $Destination + '.new'
    [System.IO.File]::Copy($Source, $temporary, $true)
    Move-Item -LiteralPath $temporary -Destination $Destination -Force
}

function Prepare-OptionalDiscordBot {
    if (-not (Test-Path -LiteralPath $DiscordBotEntryPoint -PathType Leaf)) {
        throw "Tracked Discord bot entry point is missing: $DiscordBotEntryPoint"
    }
    if (-not (Test-Path -LiteralPath (
            Join-Path $DiscordBotDirectory 'package-lock.json') -PathType Leaf)) {
        throw 'discord-bot/package-lock.json is required for reproducible npm ci installs.'
    }
    if (-not (Test-Path -LiteralPath $DiscordBotEnvironment -PathType Leaf)) {
        Write-Host 'Discord bot update/start skipped because discord-bot/.env is unavailable.' -ForegroundColor Yellow
        return
    }

    $node = Get-Command 'node.exe' -ErrorAction SilentlyContinue
    $npm = Get-Command 'npm.cmd' -ErrorAction SilentlyContinue
    if ($null -eq $node -or $null -eq $npm) {
        throw 'discord-bot/.env exists, but Node.js/npm is unavailable. Install Node.js 18 or newer.'
    }
    $versionText = (& $node.Source '--version').Trim()
    if ($LASTEXITCODE -ne 0 -or
        $versionText -notmatch '^v(?<major>\d+)') {
        throw "Could not determine the Node.js version from '$versionText'."
    }
    if ([int] $Matches.major -lt 18) {
        throw "The Discord bot requires Node.js 18 or newer; found $versionText."
    }

    Write-Step "Updating and testing Discord bot with Node $versionText"
    & $npm.Source '--prefix' $DiscordBotDirectory 'ci' '--no-audit' '--no-fund'
    if ($LASTEXITCODE -ne 0) {
        throw 'Discord bot dependencies could not be installed with npm ci.'
    }
    & $npm.Source '--prefix' $DiscordBotDirectory 'test'
    if ($LASTEXITCODE -ne 0) {
        throw 'Discord bot tests failed. Paper was not started.'
    }

    Write-Step 'Registering current Discord slash commands'
    & $npm.Source '--prefix' $DiscordBotDirectory 'run' 'register'
    if ($LASTEXITCODE -ne 0) {
        throw 'Discord slash-command registration failed. Check DISCORD_TOKEN, CLIENT_ID, GUILD_ID and network access.'
    }
    $script:DiscordNodeCommand = $node.Source
    Write-Host 'Discord bot dependencies, tests, and slash commands are current.'
}

function Install-ServerIcon {
    if (-not (Test-Path -LiteralPath $ServerIconSource -PathType Leaf)) {
        throw "Tracked server icon was not found: $ServerIconSource"
    }

    $stream = [System.IO.File]::OpenRead($ServerIconSource)
    $reader = [System.IO.BinaryReader]::new($stream)
    try {
        $header = $reader.ReadBytes(24)
    } finally {
        $reader.Dispose()
        $stream.Dispose()
    }

    $signature = [System.BitConverter]::ToString($header, 0, [Math]::Min(8, $header.Length))
    if ($header.Length -ne 24 -or
        $signature -ne '89-50-4E-47-0D-0A-1A-0A' -or
        [System.Text.Encoding]::ASCII.GetString($header, 12, 4) -ne 'IHDR') {
        throw "Tracked server icon is not a valid PNG: $ServerIconSource"
    }

    $width = [System.Net.IPAddress]::NetworkToHostOrder(
        [System.BitConverter]::ToInt32($header, 16))
    $height = [System.Net.IPAddress]::NetworkToHostOrder(
        [System.BitConverter]::ToInt32($header, 20))
    if ($width -ne 64 -or $height -ne 64) {
        throw "Minecraft server-icon.png must be 64x64; found ${width}x${height}."
    }

    Copy-Atomically -Source $ServerIconSource -Destination $ServerIconTarget
    Write-Host 'Deployed the 64x64 multiplayer server icon.'
}

function Remove-OldPluginCopies {
    param([string[]] $Patterns, [string[]] $Keep)

    $pluginsRoot = [System.IO.Path]::GetFullPath($PluginsDirectory).TrimEnd('\')
    foreach ($pattern in $Patterns) {
        foreach ($file in Get-ChildItem -LiteralPath $PluginsDirectory -File -Filter $pattern) {
            $resolved = [System.IO.Path]::GetFullPath($file.FullName)
            if ([System.IO.Path]::GetDirectoryName($resolved).TrimEnd('\') -ne $pluginsRoot) {
                throw "Refusing to remove a plugin outside $pluginsRoot."
            }
            if ($Keep -notcontains $resolved) {
                Write-Host "Removing obsolete plugin copy: $($file.Name)"
                Remove-Item -LiteralPath $resolved -Force
            }
        }
    }
}

function Install-VerifiedPlugin {
    param(
        [string] $DisplayName,
        [string] $Version,
        [string] $FileName,
        [string] $DownloadUrl,
        [string] $Sha256,
        [string] $Target,
        [string] $ExpectedPluginName
    )

    Write-Step "Checking $DisplayName $Version"
    New-Item -ItemType Directory -Path $CacheDirectory -Force | Out-Null

    if (Test-Path -LiteralPath $Target -PathType Leaf) {
        $actual = (Get-FileHash -LiteralPath $Target -Algorithm SHA256).Hash.ToLowerInvariant()
        if ($Sha256 -eq $actual) {
            Write-Host "$DisplayName $Version is already installed and verified."
            return
        }
        Write-Host "The installed $DisplayName hash is incorrect; downloading the pinned release again."
    }

    $headers = @{ 'User-Agent' = 'AnnihilationLocalLauncher/1.0' }
    $download = Join-Path $CacheDirectory ($FileName + '.download')
    Invoke-WebRequest -UseBasicParsing -Headers $headers -Uri $DownloadUrl -OutFile $download
    $actualHash = (Get-FileHash -LiteralPath $download -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($Sha256 -ne $actualHash) {
        Remove-Item -LiteralPath $download -Force -ErrorAction SilentlyContinue
        throw "$DisplayName failed SHA-256 verification. It was not installed."
    }

    Assert-PluginJar -JarPath $download -ExpectedPluginName $ExpectedPluginName
    Copy-Atomically -Source $download -Destination $Target
    Remove-Item -LiteralPath $download -Force
    Write-Host "Installed and verified $FileName."
}

function Install-Grim {
    Install-VerifiedPlugin `
        -DisplayName 'GrimAC' `
        -Version $GrimVersion `
        -FileName $GrimFileName `
        -DownloadUrl $GrimDownloadUrl `
        -Sha256 $GrimSha256 `
        -Target $GrimTarget `
        -ExpectedPluginName 'GrimAC'
}

function Install-OldCombatMechanics {
    Install-VerifiedPlugin `
        -DisplayName 'OldCombatMechanics' `
        -Version $OldCombatMechanicsVersion `
        -FileName $OldCombatMechanicsFileName `
        -DownloadUrl $OldCombatMechanicsDownloadUrl `
        -Sha256 $OldCombatMechanicsSha256 `
        -Target $OldCombatMechanicsTarget `
        -ExpectedPluginName 'OldCombatMechanics'

    if (-not (Test-Path -LiteralPath $OldCombatMechanicsConfigSource -PathType Leaf)) {
        throw "Tracked OldCombatMechanics configuration is missing: $OldCombatMechanicsConfigSource"
    }
    New-Item -ItemType Directory -Path (
        [System.IO.Path]::GetDirectoryName($OldCombatMechanicsConfigTarget)) -Force | Out-Null
    Copy-Atomically -Source $OldCombatMechanicsConfigSource -Destination $OldCombatMechanicsConfigTarget
    Write-Host 'Deployed the tracked OldCombatMechanics 1.8 combat configuration.'
}

function Install-KnockbackSync {
    Install-VerifiedPlugin `
        -DisplayName 'KnockbackSync' `
        -Version $KnockbackSyncVersion `
        -FileName $KnockbackSyncFileName `
        -DownloadUrl $KnockbackSyncDownloadUrl `
        -Sha256 $KnockbackSyncSha256 `
        -Target $KnockbackSyncTarget `
        -ExpectedPluginName 'KnockbackSync'

    if (-not (Test-Path -LiteralPath $KnockbackSyncConfigSource -PathType Leaf)) {
        throw "Tracked KnockbackSync configuration is missing: $KnockbackSyncConfigSource"
    }
    New-Item -ItemType Directory -Path (
        [System.IO.Path]::GetDirectoryName($KnockbackSyncConfigTarget)) -Force | Out-Null
    Copy-Atomically -Source $KnockbackSyncConfigSource -Destination $KnockbackSyncConfigTarget
    Write-Host 'Deployed the tracked ping-aware knockback synchronization configuration.'
}

function Install-WorldEdit {
    Install-VerifiedPlugin `
        -DisplayName 'WorldEdit' `
        -Version $WorldEditVersion `
        -FileName $WorldEditFileName `
        -DownloadUrl $WorldEditDownloadUrl `
        -Sha256 $WorldEditSha256 `
        -Target $WorldEditTarget `
        -ExpectedPluginName 'WorldEdit'
}

function Confirm-Eula {
    $accepted = $false
    if (Test-Path -LiteralPath $EulaFile -PathType Leaf) {
        $accepted = [bool] (Select-String -LiteralPath $EulaFile -Pattern '^eula\s*=\s*true\s*$' -Quiet)
    }
    if ($accepted) {
        return
    }

    Write-Host "Minecraft EULA: https://aka.ms/MinecraftEULA" -ForegroundColor Yellow
    $answer = Read-Host 'After reading it, type ACCEPT to indicate agreement'
    if ($answer -cne 'ACCEPT') {
        throw 'The EULA was not accepted. No server was started.'
    }
    [System.IO.File]::WriteAllText($EulaFile, "eula=true`r`n")
}

$script:EnvironmentConfigurationBackups =
    [System.Collections.Generic.HashSet[string]]::new(
        [System.StringComparer]::OrdinalIgnoreCase)

function Backup-EnvironmentConfiguration {
    param([string] $Path)

    $resolved = [System.IO.Path]::GetFullPath($Path)
    if ($script:EnvironmentConfigurationBackups.Add($resolved)) {
        Copy-Item -LiteralPath $resolved `
            -Destination ($resolved + '.environment-backup') -Force
    }
}

function Set-YamlScalar {
    param(
        [string] $Path,
        [string] $Pattern,
        [string] $Value,
        [string] $Description
    )

    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) {
        Write-Host "$Description will be enforced by the plugin; $Path does not exist yet." -ForegroundColor Yellow
        return
    }
    $contents = [System.IO.File]::ReadAllText($Path)
    $matches = [regex]::Matches(
        $contents,
        $Pattern,
        [System.Text.RegularExpressions.RegexOptions]::Multiline)
    if ($matches.Count -ne 1) {
        throw "Expected exactly one $Description setting in $Path, found $($matches.Count)."
    }
    $replacement = '${1}' + $Value
    $updated = [regex]::Replace(
        $contents,
        $Pattern,
        $replacement,
        [System.Text.RegularExpressions.RegexOptions]::Multiline)
    if ($updated -ne $contents) {
        Backup-EnvironmentConfiguration -Path $Path
        [System.IO.File]::WriteAllText($Path + '.new', $updated)
        Move-Item -LiteralPath ($Path + '.new') -Destination $Path -Force
    }
}

function Set-SpigotVanillaAdvancementsDisabled {
    param([string] $Path)

    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) {
        Write-Host "Vanilla advancements will be blocked by the plugin; $Path does not exist yet." -ForegroundColor Yellow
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
        if ($section -ge 0 -and $lines[$index] -match '^  disabled:\s*$') {
            $disabled = $index
            break
        }
    }
    if ($disabled -lt 0) {
        throw "Could not find advancements.disabled in $Path."
    }
    $listStart = $disabled + 1
    $listEnd = $listStart
    while ($listEnd -lt $lines.Count -and $lines[$listEnd] -match '^  - ') {
        $listEnd++
    }
    if ($listEnd -eq $listStart + 1 -and
            $lines[$listStart] -eq '  - minecraft') {
        return
    }
    while ($listStart -lt $lines.Count -and $lines[$listStart] -match '^  - ') {
        $lines.RemoveAt($listStart)
    }
    $lines.Insert($listStart, '  - minecraft')
    Backup-EnvironmentConfiguration -Path $Path
    [System.IO.File]::WriteAllLines($Path + '.new', $lines)
    Move-Item -LiteralPath ($Path + '.new') -Destination $Path -Force
}

function Set-AnnihilationServerEnvironment {
    Write-Step 'Applying Annihilation world restrictions'
    $paperGlobal = Join-Path $ServerRoot 'config\paper-global.yml'
    $bukkit = Join-Path $ServerRoot 'bukkit.yml'
    $spigot = Join-Path $ServerRoot 'spigot.yml'

    Set-YamlScalar -Path $paperGlobal `
        -Pattern '^(\s{2}enable-nether:\s*).*$' `
        -Value 'false' `
        -Description 'Paper misc.enable-nether'
    Set-YamlScalar -Path $bukkit `
        -Pattern '^(\s{2}allow-end:\s*).*$' `
        -Value 'false' `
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
            -Value '0' `
            -Description "Bukkit spawn-limits.$category"
    }
    Set-SpigotVanillaAdvancementsDisabled -Path $spigot
    Write-Host 'Disabled Nether/End loading, vanilla advancements, and natural spawn limits.'
}

function Assert-ServerNotRunning {
    $properties = Join-Path $ServerRoot 'server.properties'
    if (-not (Test-Path -LiteralPath $properties -PathType Leaf)) {
        return
    }
    $portLine = Get-Content -LiteralPath $properties | Where-Object { $_ -match '^server-port=(\d+)$' } | Select-Object -First 1
    if ($null -eq $portLine) {
        return
    }
    $port = [int] ([regex]::Match($portLine, '\d+').Value)
    try {
        if (Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction Stop) {
            throw "TCP port $port is already in use. The server may already be running."
        }
    } catch [Microsoft.PowerShell.Cmdletization.Cim.CimJobException] {
        # Port inspection can be unavailable on restricted Windows accounts.
    }
}

function Remove-WorldRuntimeData {
    param([string] $WorldPath)

    foreach ($child in @('playerdata', 'players', 'stats', 'advancements')) {
        $path = [System.IO.Path]::Combine($WorldPath, $child)
        if (-not $path.StartsWith($WorldPath, [System.StringComparison]::OrdinalIgnoreCase)) {
            throw "Refusing to clean a path outside $WorldPath."
        }
        if ([System.IO.Directory]::Exists($path)) {
            [System.IO.Directory]::Delete($path, $true)
        }
    }
    $sessionLock = [System.IO.Path]::Combine($WorldPath, 'session.lock')
    if ([System.IO.File]::Exists($sessionLock)) {
        [System.IO.File]::Delete($sessionLock)
    }
}

function Install-PendingWorldReplacements {
    if (-not (Test-Path -LiteralPath $PendingWorldReplacementDirectory -PathType Container)) {
        return
    }

    Write-Step 'Applying pending world replacements'
    $serverRootResolved = [System.IO.Path]::GetFullPath($ServerRoot).TrimEnd('\')
    $pendingRootResolved = [System.IO.Path]::GetFullPath($PendingWorldReplacementDirectory).TrimEnd('\')
    if (-not $pendingRootResolved.StartsWith($serverRootResolved, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "Pending world directory escapes the server root: $PendingWorldReplacementDirectory"
    }

    foreach ($pending in Get-ChildItem -LiteralPath $PendingWorldReplacementDirectory -Directory) {
        $worldName = $pending.Name
        if ($worldName -notmatch '^[A-Za-z0-9_.-]{1,64}$') {
            throw "Refusing pending world replacement with unsafe name: $worldName"
        }
        $source = [System.IO.Path]::GetFullPath($pending.FullName)
        if (-not $source.StartsWith($pendingRootResolved, [System.StringComparison]::OrdinalIgnoreCase)) {
            throw "Pending world source escapes the pending root: $source"
        }
        if (-not (Test-Path -LiteralPath (Join-Path $source 'level.dat') -PathType Leaf)) {
            throw "Pending world replacement is missing level.dat: $source"
        }

        $target = [System.IO.Path]::GetFullPath((Join-Path $ServerRoot $worldName))
        if (-not $target.StartsWith($serverRootResolved, [System.StringComparison]::OrdinalIgnoreCase)) {
            throw "World replacement target escapes the server root: $target"
        }
        if ($target -eq $serverRootResolved) {
            throw 'Refusing to replace the server root as a world.'
        }

        if ([System.IO.Directory]::Exists($target)) {
            [System.IO.Directory]::Delete($target, $true)
        }
        Copy-Item -LiteralPath $source -Destination $target -Recurse -Force
        Remove-WorldRuntimeData -WorldPath $target
        [System.IO.Directory]::Delete($source, $true)
        Write-Host "Replaced world '$worldName' from pending staging."
    }

    if (-not (Get-ChildItem -LiteralPath $PendingWorldReplacementDirectory -Force)) {
        [System.IO.Directory]::Delete($PendingWorldReplacementDirectory, $false)
    }
}

function Start-OptionalDiscordBot {
    if ($null -eq $script:DiscordNodeCommand) {
        Write-Host 'Discord bot was not started because it was not configured.' -ForegroundColor Yellow
        return $null
    }

    $logs = Join-Path $ServerRoot 'logs'
    New-Item -ItemType Directory -Path $logs -Force | Out-Null
    Write-Host 'Starting the tested Discord bot in the background.'
    return Start-Process -FilePath $script:DiscordNodeCommand -ArgumentList @($DiscordBotEntryPoint) -WorkingDirectory $DiscordBotDirectory `
        -WindowStyle Hidden -RedirectStandardOutput (Join-Path $logs 'discord-bot.out.log') `
        -RedirectStandardError (Join-Path $logs 'discord-bot.err.log') -PassThru
}

$createdNew = $false
$discordBotProcess = $null
$mutex = [System.Threading.Mutex]::new($true, 'Local\AnnihilationServerLauncher', [ref] $createdNew)
if (-not $createdNew) {
    $mutex.Dispose()
    Write-Host 'The Annihilation launcher is already running.' -ForegroundColor Red
    exit 1
}

try {
    Set-Location -LiteralPath $ServerRoot
    Write-Host 'Annihilation one-click launcher' -ForegroundColor Green
    Write-Host "Server directory: $ServerRoot"

    Assert-Directory -Path $PluginProject -Description 'AnnihilationPlugin project'
    Assert-Directory -Path $AnticheatProject -Description 'AnnihilationAnticheat project'
    New-Item -ItemType Directory -Path $PluginsDirectory -Force | Out-Null
    Assert-ServerNotRunning
    Install-PendingWorldReplacements
    $java = Get-JavaCommand
    $gradle = Get-GradleCommand
    Confirm-Eula
    Set-AnnihilationServerEnvironment

    Invoke-ProjectBuild -Gradle $gradle -Project $PluginProject -DisplayName 'complete Annihilation project'

    Write-Step 'Deploying successful plugin builds'
    $gameJar = Get-BinaryJar -Directory (Join-Path $PluginProject 'build\libs') -Description 'AnnihilationPlugin'
    $anticheatJar = Get-BinaryJar -Directory (Join-Path $AnticheatProject 'anticheat-bridge\build\libs') -Description 'AnnihilationAnticheat'
    Assert-PluginJar -JarPath $gameJar -ExpectedPluginName 'AnnihilationPlugin'
    Assert-PluginJar -JarPath $anticheatJar -ExpectedPluginName 'AnnihilationAnticheat'

    $gameTarget = Join-Path $PluginsDirectory ([System.IO.Path]::GetFileName($gameJar))
    $anticheatTarget = Join-Path $PluginsDirectory ([System.IO.Path]::GetFileName($anticheatJar))
    Copy-Atomically -Source $gameJar -Destination $gameTarget
    Copy-Atomically -Source $anticheatJar -Destination $anticheatTarget
    Install-ServerIcon
    Remove-OldPluginCopies -Patterns @('AnnihilationPlugin-*.jar', 'AnnihilationAnticheat-*.jar') -Keep @($gameTarget, $anticheatTarget)
    Write-Host "Deployed $([System.IO.Path]::GetFileName($gameTarget))."
    Write-Host "Deployed $([System.IO.Path]::GetFileName($anticheatTarget))."

    Install-Grim
    Remove-OldPluginCopies -Patterns @('grimac*.jar', 'GrimAC*.jar') -Keep @($GrimTarget)
    Remove-OldPluginCopies -Patterns @('packetevents*.jar', 'PacketEvents*.jar') -Keep @()
    Install-OldCombatMechanics
    Remove-OldPluginCopies `
        -Patterns @('OldCombatMechanics.jar', 'OldCombatMechanics-*.jar') `
        -Keep @($OldCombatMechanicsTarget)
    Install-KnockbackSync
    Remove-OldPluginCopies `
        -Patterns @('KnockbackSync.jar', 'KnockbackSync-*.jar', 'knockbacksync-*.jar') `
        -Keep @($KnockbackSyncTarget)
    Install-WorldEdit
    Remove-OldPluginCopies `
        -Patterns @('WorldEdit.jar', 'WorldEdit-*.jar', 'worldedit-bukkit-*.jar') `
        -Keep @($WorldEditTarget)
    Prepare-OptionalDiscordBot

    if ($DeployOnly) {
        Write-Step 'Plugin and Discord deployment validation complete; server start was skipped'
        exit 0
    }

    if (-not (Test-Path -LiteralPath $PaperJar -PathType Leaf)) {
        throw "paper.jar is missing. Download a stable Paper 1.21.11 server jar from https://papermc.io/downloads/paper and save it as $PaperJar."
    }
    if ((Get-Item -LiteralPath $PaperJar).Length -lt 10MB) {
        throw 'paper.jar is unexpectedly small and may be corrupt.'
    }

    Write-Step 'Starting Paper 1.21.11'
    Write-Host 'Use the server command "stop" for a clean shutdown.' -ForegroundColor Yellow
    $discordBotProcess = Start-OptionalDiscordBot
    & $java '-Xms2G' '-Xmx4G' '-jar' $PaperJar '--nogui'
    $serverExit = $LASTEXITCODE
    if ($serverExit -ne 0) {
        throw "Paper exited with code $serverExit. Review the server log above and logs/latest.log."
    }
} catch {
    Write-Host "`nLAUNCH FAILED: $($_.Exception.Message)" -ForegroundColor Red
    exit 1
} finally {
    if ($null -ne $discordBotProcess -and -not $discordBotProcess.HasExited) {
        Stop-Process -Id $discordBotProcess.Id -Force -ErrorAction SilentlyContinue
    }
    if ($createdNew) {
        try { $mutex.ReleaseMutex() } catch { }
    }
    $mutex.Dispose()
}

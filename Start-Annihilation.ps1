[CmdletBinding()]
param(
    [string] $ServerRoot,
    [switch] $ValidateOnly
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$ScriptRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
if ([string]::IsNullOrWhiteSpace($ServerRoot)) {
    if (Test-Path -LiteralPath (
            Join-Path $ScriptRoot 'AnnihilationPlugin') -PathType Container) {
        $ServerRoot = $ScriptRoot
        $ProjectRoot = Join-Path $ScriptRoot 'AnnihilationPlugin'
    } elseif ((Test-Path -LiteralPath (
            Join-Path $ScriptRoot 'src') -PathType Container) -and
            (Test-Path -LiteralPath (
            Join-Path $ScriptRoot 'anticheat') -PathType Container)) {
        $ProjectRoot = $ScriptRoot
        $ServerRoot = Split-Path -Parent $ScriptRoot
    } else {
        throw 'Could not locate AnnihilationPlugin beside or beneath the launcher.'
    }
} else {
    $ServerRoot = [System.IO.Path]::GetFullPath($ServerRoot)
    if ((Test-Path -LiteralPath (
            Join-Path $ScriptRoot 'src') -PathType Container) -and
            (Test-Path -LiteralPath (
            Join-Path $ScriptRoot 'anticheat') -PathType Container)) {
        $ProjectRoot = $ScriptRoot
    } else {
        $ProjectRoot = Join-Path $ServerRoot 'AnnihilationPlugin'
    }
}
$ServerRoot = [System.IO.Path]::GetFullPath($ServerRoot)
$ProjectRoot = [System.IO.Path]::GetFullPath($ProjectRoot)
$PluginsDirectory = Join-Path $ServerRoot 'plugins'
$PaperJar = Join-Path $ServerRoot 'paper.jar'
$EulaFile = Join-Path $ServerRoot 'eula.txt'
$DiscordDirectory = Join-Path $ProjectRoot 'discord-bot'
$DiscordEntry = Join-Path $DiscordDirectory 'src\index.js'
$DiscordEnvironment = Join-Path $DiscordDirectory '.env'
$DiscordPidFile = Join-Path $ServerRoot 'logs\discord-bot.pid'
$PendingWorldDirectory = Join-Path $ServerRoot 'pending-world-replacements'

$RequiredPlugins = [ordered]@{
    'Annihilation game plugin' = Join-Path $PluginsDirectory 'AnnihilationPlugin.jar'
    'Annihilation anticheat bridge' = Join-Path $PluginsDirectory 'AnnihilationAnticheat.jar'
    'GrimAC 2.3.73' = Join-Path $PluginsDirectory 'grimac-bukkit-2.3.73.jar'
    'OldCombatMechanics 2.5.1' = Join-Path $PluginsDirectory 'OldCombatMechanics-2.5.1.jar'
    'KnockbackSync 1.3.6-dev-b141' = Join-Path $PluginsDirectory 'knockbacksync-bukkit-1.3.6-dev-b141.jar'
    'WorldEdit 7.3.19' = Join-Path $PluginsDirectory 'worldedit-bukkit-7.3.19.jar'
}
$PinnedHashes = @{
    'GrimAC 2.3.73' = 'a095331a8ba47286b27bdb9b51f0d35ae4a227632a2c50b25cedba85439f1810'
    'OldCombatMechanics 2.5.1' = '51cd75c0e51ace79e240bee066316f3e3c33a57b16b2b831c92963e3f00f9a9a'
    'KnockbackSync 1.3.6-dev-b141' = '022ab1edc79be5834035fb84cb83c7020e027d2338bea14d8cfaec12674486b9'
    'WorldEdit 7.3.19' = '639f7df29a4ec739885f19a101f497318ddc8e3da20473939908dff834e540df'
}

function Write-Step {
    param([Parameter(Mandatory)][string] $Message)
    Write-Host "`n==> $Message" -ForegroundColor Cyan
}

function Assert-File {
    param(
        [Parameter(Mandatory)][string] $Path,
        [Parameter(Mandatory)][string] $Description,
        [long] $MinimumBytes = 1
    )
    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) {
        throw "$Description is missing: $Path`nRun the coding deployment workflow to verify and install the runtime before starting the server."
    }
    if ((Get-Item -LiteralPath $Path).Length -lt $MinimumBytes) {
        throw "$Description is unexpectedly small or empty: $Path"
    }
}

function Assert-Directory {
    param(
        [Parameter(Mandatory)][string] $Path,
        [Parameter(Mandatory)][string] $Description
    )
    if (-not (Test-Path -LiteralPath $Path -PathType Container)) {
        throw "$Description is missing: $Path"
    }
}

function Assert-FilePattern {
    param(
        [Parameter(Mandatory)][string] $Path,
        [Parameter(Mandatory)][string] $Pattern,
        [Parameter(Mandatory)][string] $Description
    )
    Assert-File -Path $Path -Description $Description
    if (-not (Select-String -LiteralPath $Path -Pattern $Pattern -Quiet)) {
        throw "$Description is not configured correctly in $Path. Run the coding deployment workflow again."
    }
}

function Assert-PluginIdentity {
    param(
        [Parameter(Mandatory)][string] $Path,
        [Parameter(Mandatory)][string] $ExpectedName
    )
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $archive = [System.IO.Compression.ZipFile]::OpenRead($Path)
    try {
        $entry = $archive.GetEntry('plugin.yml')
        if ($null -eq $entry) {
            throw "$Path does not contain plugin.yml."
        }
        $reader = [System.IO.StreamReader]::new($entry.Open())
        try {
            $descriptor = $reader.ReadToEnd()
        } finally {
            $reader.Dispose()
        }
        $escaped = [regex]::Escape($ExpectedName)
        if ($descriptor -notmatch "(?m)^name:\s*['`"]?$escaped['`"]?\s*$") {
            throw "$Path is not the expected $ExpectedName plugin."
        }
    } finally {
        $archive.Dispose()
    }
}

function Assert-ServerIcon {
    param([Parameter(Mandatory)][string] $Path)
    $stream = [System.IO.File]::OpenRead($Path)
    $reader = [System.IO.BinaryReader]::new($stream)
    try {
        $header = $reader.ReadBytes(24)
    } finally {
        $reader.Dispose()
        $stream.Dispose()
    }
    $signature = [System.BitConverter]::ToString(
        $header, 0, [Math]::Min(8, $header.Length))
    if ($header.Length -ne 24 -or
            $signature -ne '89-50-4E-47-0D-0A-1A-0A' -or
            [System.Text.Encoding]::ASCII.GetString(
                $header, 12, 4) -ne 'IHDR') {
        throw "Server icon is not a valid PNG: $Path"
    }
    $width = [System.Net.IPAddress]::NetworkToHostOrder(
        [System.BitConverter]::ToInt32($header, 16))
    $height = [System.Net.IPAddress]::NetworkToHostOrder(
        [System.BitConverter]::ToInt32($header, 20))
    if ($width -ne 64 -or $height -ne 64) {
        throw "Minecraft server icon must be 64x64; found ${width}x${height}."
    }
}

function Get-Java21 {
    $command = Get-Command 'java.exe' -ErrorAction SilentlyContinue
    if ($null -eq $command) {
        throw 'Java 21 is missing from PATH.'
    }
    $startInfo = [System.Diagnostics.ProcessStartInfo]::new()
    $startInfo.FileName = $command.Source
    $startInfo.Arguments = '-version'
    $startInfo.UseShellExecute = $false
    $startInfo.RedirectStandardOutput = $true
    $startInfo.RedirectStandardError = $true
    $process = [System.Diagnostics.Process]::Start($startInfo)
    $versionText = $process.StandardError.ReadToEnd() +
            $process.StandardOutput.ReadToEnd()
    $process.WaitForExit()
    if ($process.ExitCode -ne 0 -or
            $versionText -notmatch 'version\s+"(?<major>\d+)' -or
            [int] $Matches.major -ne 21) {
        throw "Paper 1.21.11 requires Java 21. Found: $versionText"
    }
    return $command.Source
}

function Get-Node18 {
    $command = Get-Command 'node.exe' -ErrorAction SilentlyContinue
    if ($null -eq $command) {
        throw 'discord-bot/.env exists, but Node.js is missing from PATH.'
    }
    $version = (& $command.Source '--version').Trim()
    if ($LASTEXITCODE -ne 0 -or
            $version -notmatch '^v(?<major>\d+)' -or
            [int] $Matches.major -lt 18) {
        throw "The Discord bot requires Node.js 18 or newer; found '$version'."
    }
    return $command.Source
}

function Get-ServerPort {
    $properties = Join-Path $ServerRoot 'server.properties'
    Assert-File -Path $properties -Description 'server.properties'
    $match = Select-String -LiteralPath $properties `
        -Pattern '^server-port=(\d+)$' | Select-Object -First 1
    if ($null -eq $match) {
        return 25565
    }
    return [int] $match.Matches[0].Groups[1].Value
}

function Test-PortListening {
    param([Parameter(Mandatory)][int] $Port)
    try {
        return $null -ne (Get-NetTCPConnection -State Listen `
            -LocalPort $Port -ErrorAction Stop | Select-Object -First 1)
    } catch [Microsoft.PowerShell.Cmdletization.Cim.CimJobException] {
        return $false
    }
}

function Assert-RuntimeFiles {
    Write-Step 'Validating installed runtime files'
    Assert-Directory -Path $ProjectRoot `
        -Description 'AnnihilationPlugin project'
    Assert-Directory -Path $PluginsDirectory `
        -Description 'Paper plugins directory'
    Assert-File -Path $PaperJar -Description 'Paper server JAR' `
        -MinimumBytes 10MB
    Assert-File -Path $EulaFile -Description 'Minecraft EULA file'
    if (-not (Select-String -LiteralPath $EulaFile `
            -Pattern '^eula\s*=\s*true\s*$' -Quiet)) {
        throw "The Minecraft EULA has not been accepted in $EulaFile. Read https://aka.ms/MinecraftEULA and set eula=true only if you agree."
    }
    foreach ($entry in $RequiredPlugins.GetEnumerator()) {
        Assert-File -Path $entry.Value -Description $entry.Key `
            -MinimumBytes 1KB
        if ($PinnedHashes.ContainsKey($entry.Key)) {
            $actual = (Get-FileHash -LiteralPath $entry.Value `
                -Algorithm SHA256).Hash.ToLowerInvariant()
            if ($actual -ne $PinnedHashes[$entry.Key]) {
                throw "$($entry.Key) failed its installed SHA-256 check: $($entry.Value)"
            }
        }
    }
    Assert-PluginIdentity -Path $RequiredPlugins[
        'Annihilation game plugin'] -ExpectedName 'AnnihilationPlugin'
    Assert-PluginIdentity -Path $RequiredPlugins[
        'Annihilation anticheat bridge'] `
        -ExpectedName 'AnnihilationAnticheat'
    Assert-File -Path (Join-Path $PluginsDirectory `
        'OldCombatMechanics\config.yml') `
        -Description 'OldCombatMechanics configuration'
    Assert-File -Path (Join-Path $PluginsDirectory `
        'KnockbackSync\config.yml') `
        -Description 'KnockbackSync configuration'
    $serverIcon = Join-Path $ServerRoot 'server-icon.png'
    Assert-File -Path $serverIcon -Description 'server icon'
    Assert-ServerIcon -Path $serverIcon
    Assert-FilePattern -Path (Join-Path $ServerRoot `
        'config\paper-global.yml') `
        -Pattern '^\s{2}enable-nether:\s*false\s*$' `
        -Description 'Paper Nether restriction'
    Assert-FilePattern -Path (Join-Path $ServerRoot 'bukkit.yml') `
        -Pattern '^\s{2}allow-end:\s*false\s*$' `
        -Description 'Bukkit End restriction'
    foreach ($category in @(
        'monsters',
        'animals',
        'water-animals',
        'water-ambient',
        'water-underground-creature',
        'axolotls',
        'ambient')) {
        Assert-FilePattern -Path (Join-Path $ServerRoot 'bukkit.yml') `
            -Pattern "^\s{2}$([regex]::Escape($category)):\s*0\s*$" `
            -Description "Bukkit natural-spawn restriction for $category"
    }
    Assert-FilePattern -Path (Join-Path $ServerRoot 'spigot.yml') `
        -Pattern '^\s*-\s*minecraft\s*$' `
        -Description 'vanilla advancement restriction'
    $java = Get-Java21
    Write-Host "Java 21: $java"

    if (Test-Path -LiteralPath $DiscordEnvironment -PathType Leaf) {
        Assert-File -Path $DiscordEntry `
            -Description 'Discord bot entry point'
        Assert-File -Path (Join-Path $DiscordDirectory `
            'package-lock.json') `
            -Description 'Discord dependency lock'
        Assert-Directory -Path (Join-Path $DiscordDirectory `
            'node_modules\discord.js') `
            -Description 'preinstalled Discord dependencies'
        $node = Get-Node18
        Write-Host "Configured Discord bot: $node"
    } else {
        Write-Host 'Discord bot is optional and not configured because discord-bot/.env is absent.' `
            -ForegroundColor Yellow
    }
    return $java
}

function Find-DiscordProcess {
    if (Test-Path -LiteralPath $DiscordPidFile -PathType Leaf) {
        $stored = [System.IO.File]::ReadAllText($DiscordPidFile).Trim()
        if ($stored -match '^\d+$') {
            $process = Get-Process -Id ([int] $stored) `
                -ErrorAction SilentlyContinue
            if ($null -ne $process -and
                    $process.ProcessName -match '^node') {
                return $process
            }
        }
        Remove-Item -LiteralPath $DiscordPidFile -Force `
            -ErrorAction SilentlyContinue
    }
    try {
        $escaped = [regex]::Escape($DiscordEntry)
        $candidate = Get-CimInstance Win32_Process |
            Where-Object {
                $_.Name -match '^node(\.exe)?$' -and
                $_.CommandLine -match $escaped
            } | Select-Object -First 1
        if ($null -ne $candidate) {
            return Get-Process -Id $candidate.ProcessId `
                -ErrorAction SilentlyContinue
        }
    } catch {
        # PID tracking remains available if process command lines are restricted.
    }
    return $null
}

function Start-DiscordBot {
    if (-not (Test-Path -LiteralPath $DiscordEnvironment -PathType Leaf)) {
        return [pscustomobject]@{
            Process = $null
            StartedHere = $false
        }
    }
    $existing = Find-DiscordProcess
    if ($null -ne $existing) {
        Write-Host "Discord bot is already running as PID $($existing.Id)."
        return [pscustomobject]@{
            Process = $existing
            StartedHere = $false
        }
    }
    $node = Get-Node18
    $logs = Join-Path $ServerRoot 'logs'
    New-Item -ItemType Directory -Path $logs -Force | Out-Null
    $process = Start-Process -FilePath $node `
        -ArgumentList @($DiscordEntry) `
        -WorkingDirectory $DiscordDirectory -WindowStyle Hidden `
        -RedirectStandardOutput (Join-Path $logs 'discord-bot.out.log') `
        -RedirectStandardError (Join-Path $logs 'discord-bot.err.log') `
        -PassThru
    if ($process.WaitForExit(1000)) {
        throw "Discord bot exited immediately with code $($process.ExitCode). Review logs\discord-bot.err.log."
    }
    [System.IO.File]::WriteAllText(
        $DiscordPidFile, [string] $process.Id)
    Write-Host "Started Discord bot as PID $($process.Id)."
    return [pscustomobject]@{
        Process = $process
        StartedHere = $true
    }
}

function Remove-WorldRuntimeData {
    param([Parameter(Mandatory)][string] $WorldPath)
    foreach ($child in @(
        'playerdata',
        'players',
        'stats',
        'advancements')) {
        $path = [System.IO.Path]::Combine($WorldPath, $child)
        if (-not $path.StartsWith(
                $WorldPath,
                [System.StringComparison]::OrdinalIgnoreCase)) {
            throw "Refusing to clean a path outside $WorldPath."
        }
        if ([System.IO.Directory]::Exists($path)) {
            [System.IO.Directory]::Delete($path, $true)
        }
    }
    $sessionLock = [System.IO.Path]::Combine(
        $WorldPath, 'session.lock')
    if ([System.IO.File]::Exists($sessionLock)) {
        [System.IO.File]::Delete($sessionLock)
    }
}

function Install-PendingWorldReplacements {
    if (-not (Test-Path -LiteralPath $PendingWorldDirectory `
            -PathType Container)) {
        return
    }
    Write-Step 'Applying pending world replacements'
    $serverResolved = $ServerRoot.TrimEnd('\')
    $pendingResolved = [System.IO.Path]::GetFullPath(
        $PendingWorldDirectory).TrimEnd('\')
    if (-not $pendingResolved.StartsWith(
            "$serverResolved\",
            [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "Pending world directory escapes the server root: $PendingWorldDirectory"
    }
    foreach ($pending in Get-ChildItem -LiteralPath `
            $PendingWorldDirectory -Directory) {
        if ($pending.Name -notmatch '^[A-Za-z0-9_.-]{1,64}$') {
            throw "Unsafe pending world name: $($pending.Name)"
        }
        $source = [System.IO.Path]::GetFullPath($pending.FullName)
        Assert-File -Path (Join-Path $source 'level.dat') `
            -Description "pending world '$($pending.Name)' level.dat"
        $target = [System.IO.Path]::GetFullPath(
            (Join-Path $ServerRoot $pending.Name))
        if (-not $target.StartsWith(
                "$serverResolved\",
                [System.StringComparison]::OrdinalIgnoreCase)) {
            throw "Pending world target escapes the server root: $target"
        }
        if ([System.IO.Directory]::Exists($target)) {
            [System.IO.Directory]::Delete($target, $true)
        }
        Copy-Item -LiteralPath $source -Destination $target `
            -Recurse -Force
        Remove-WorldRuntimeData -WorldPath $target
        [System.IO.Directory]::Delete($source, $true)
        Write-Host "Installed pending world '$($pending.Name)'."
    }
    if (-not (Get-ChildItem -LiteralPath $PendingWorldDirectory `
            -Force)) {
        [System.IO.Directory]::Delete(
            $PendingWorldDirectory, $false)
    }
}

$discord = $null
$paperStartedHere = $false
$keepDiscordRunning = $false
$mutex = $null
$createdNew = $false
try {
    Set-Location -LiteralPath $ServerRoot
    Write-Host 'Annihilation runtime launcher' -ForegroundColor Green
    Write-Host "Server directory: $ServerRoot"
    $java = Assert-RuntimeFiles
    $serverPort = Get-ServerPort

    if ($ValidateOnly) {
        Write-Host "`nRUNTIME VALIDATION PASSED" -ForegroundColor Green
        Write-Host 'No build, tests, downloads, dependency installation, or process startup was performed.'
        exit 0
    }

    $mutex = [System.Threading.Mutex]::new(
        $true,
        'Local\AnnihilationServerLauncher',
        [ref] $createdNew)
    if (-not $createdNew) {
        Write-Host 'The Annihilation runtime is already managed by another start.bat window.'
        exit 0
    }

    $paperAlreadyRunning = Test-PortListening -Port $serverPort
    if (-not $paperAlreadyRunning) {
        Install-PendingWorldReplacements
    }

    Write-Step 'Starting configured runtime services'
    $discord = Start-DiscordBot
    if ($paperAlreadyRunning) {
        Write-Host "Paper is already listening on port $serverPort; a duplicate server was not started."
        $keepDiscordRunning = $discord.StartedHere
        exit 0
    }

    Write-Step 'Starting Paper 1.21.11'
    Write-Host 'Use the server command "stop" for a clean shutdown.' `
        -ForegroundColor Yellow
    $paperStartedHere = $true
    & $java '-Xms2G' '-Xmx4G' '-jar' $PaperJar '--nogui'
    if ($LASTEXITCODE -ne 0) {
        throw "Paper exited with code $LASTEXITCODE. Review logs\latest.log."
    }
    Write-Host 'Paper stopped cleanly.'
    exit 0
} catch {
    Write-Host "`nLAUNCH FAILED: $($_.Exception.Message)" `
        -ForegroundColor Red
    exit 1
} finally {
    if ($null -ne $discord -and $discord.StartedHere -and
            -not $keepDiscordRunning -and
            $null -ne $discord.Process -and
            -not $discord.Process.HasExited) {
        Stop-Process -Id $discord.Process.Id -Force `
            -ErrorAction SilentlyContinue
        Remove-Item -LiteralPath $DiscordPidFile -Force `
            -ErrorAction SilentlyContinue
    }
    if ($null -ne $mutex) {
        if ($createdNew) {
            try {
                $mutex.ReleaseMutex()
            } catch {
                # The process is already terminating.
            }
        }
        $mutex.Dispose()
    }
}

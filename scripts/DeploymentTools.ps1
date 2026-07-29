Set-StrictMode -Version Latest

function Write-DeploymentStep {
    param([Parameter(Mandatory)][string] $Message)
    Write-Host "`n==> $Message" -ForegroundColor Cyan
}

function Assert-RequiredDirectory {
    param(
        [Parameter(Mandatory)][string] $Path,
        [Parameter(Mandatory)][string] $Description
    )
    if (-not (Test-Path -LiteralPath $Path -PathType Container)) {
        throw "$Description is missing: $Path"
    }
}

function Assert-RequiredFile {
    param(
        [Parameter(Mandatory)][string] $Path,
        [Parameter(Mandatory)][string] $Description,
        [long] $MinimumBytes = 1
    )
    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) {
        throw "$Description is missing: $Path"
    }
    if ((Get-Item -LiteralPath $Path).Length -lt $MinimumBytes) {
        throw "$Description is unexpectedly small or empty: $Path"
    }
}

function Get-Java21Command {
    $command = Get-Command 'java.exe' -ErrorAction SilentlyContinue
    if ($null -eq $command) {
        throw 'Java was not found. Install a 64-bit Java 21 JDK and add java.exe to PATH.'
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
            $versionText -notmatch 'version\s+"(?<major>\d+)') {
        throw "Could not determine the Java version from: $versionText"
    }
    if ([int] $Matches.major -ne 21) {
        throw "Paper 1.21.11 requires Java 21; found Java $($Matches.major) at $($command.Source)."
    }
    return $command.Source
}

function Get-Node18Command {
    $command = Get-Command 'node.exe' -ErrorAction SilentlyContinue
    if ($null -eq $command) {
        throw 'Node.js was not found. The configured Discord bot requires Node.js 18 or newer.'
    }
    $versionText = (& $command.Source '--version').Trim()
    if ($LASTEXITCODE -ne 0 -or
            $versionText -notmatch '^v(?<major>\d+)') {
        throw "Could not determine the Node.js version from '$versionText'."
    }
    if ([int] $Matches.major -lt 18) {
        throw "The Discord bot requires Node.js 18 or newer; found $versionText."
    }
    return $command.Source
}

function Get-SingleProductionJar {
    param(
        [Parameter(Mandatory)][string] $Directory,
        [Parameter(Mandatory)][string] $Description
    )
    Assert-RequiredDirectory -Path $Directory -Description "$Description output directory"
    $jars = @(Get-ChildItem -LiteralPath $Directory -File -Filter '*.jar' |
        Where-Object {
            $_.Name -notmatch '(?i)-(plain|sources|javadoc|tests?|fixtures)\.jar$'
        })
    if ($jars.Count -eq 0) {
        throw "No production $Description JAR exists in $Directory."
    }
    if ($jars.Count -ne 1) {
        throw "Ambiguous production $Description JARs in $Directory`: $($jars.Name -join ', ')"
    }
    if ($jars[0].Length -le 0) {
        throw "The production $Description JAR is empty: $($jars[0].FullName)"
    }
    return $jars[0].FullName
}

function Assert-PluginJar {
    param(
        [Parameter(Mandatory)][string] $JarPath,
        [Parameter(Mandatory)][string] $ExpectedPluginName
    )
    Assert-RequiredFile -Path $JarPath -Description "$ExpectedPluginName JAR"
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
        $escapedName = [regex]::Escape($ExpectedPluginName)
        if ($descriptor -notmatch "(?m)^name:\s*['`"]?$escapedName['`"]?\s*$") {
            throw "$JarPath is not the expected $ExpectedPluginName plugin."
        }
    } finally {
        $archive.Dispose()
    }
}

function Assert-MinecraftServerIcon {
    param([Parameter(Mandatory)][string] $Path)
    Assert-RequiredFile -Path $Path -Description 'Minecraft server icon'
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

function Get-Sha256 {
    param([Parameter(Mandatory)][string] $Path)
    return (Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash.ToLowerInvariant()
}

function Get-CompatibleRelativePath {
    param(
        [Parameter(Mandatory)][string] $Root,
        [Parameter(Mandatory)][string] $Path
    )
    $rootFull = [System.IO.Path]::GetFullPath($Root).TrimEnd('\') + '\'
    $pathFull = [System.IO.Path]::GetFullPath($Path)
    $rootUri = [Uri]::new($rootFull)
    $pathUri = [Uri]::new($pathFull)
    if ($rootUri.Scheme -ne $pathUri.Scheme) {
        return $pathFull
    }
    return [Uri]::UnescapeDataString(
        $rootUri.MakeRelativeUri($pathUri).ToString()).Replace('/', '\')
}

function Get-FileSetSha256 {
    param(
        [Parameter(Mandatory)][string] $Root,
        [Parameter(Mandatory)][string[]] $RelativePaths
    )
    $lines = foreach ($relative in ($RelativePaths | Sort-Object)) {
        $path = Join-Path $Root $relative
        Assert-RequiredFile -Path $path -Description "verification input '$relative'"
        "$relative=$(Get-Sha256 -Path $path)"
    }
    $bytes = [System.Text.Encoding]::UTF8.GetBytes(($lines -join "`n"))
    $sha = [System.Security.Cryptography.SHA256]::Create()
    try {
        return [System.BitConverter]::ToString(
            $sha.ComputeHash($bytes)).Replace('-', '').ToLowerInvariant()
    } finally {
        $sha.Dispose()
    }
}

function Copy-FileAtomically {
    param(
        [Parameter(Mandatory)][string] $Source,
        [Parameter(Mandatory)][string] $Destination,
        [string] $BackupDirectory
    )
    Assert-RequiredFile -Path $Source -Description 'installation source'
    $destinationDirectory = [System.IO.Path]::GetDirectoryName(
        [System.IO.Path]::GetFullPath($Destination))
    New-Item -ItemType Directory -Path $destinationDirectory -Force |
            Out-Null
    if ($BackupDirectory -and
            (Test-Path -LiteralPath $Destination -PathType Leaf)) {
        New-Item -ItemType Directory -Path $BackupDirectory -Force |
                Out-Null
        Copy-Item -LiteralPath $Destination -Destination (
            Join-Path $BackupDirectory (
                [System.IO.Path]::GetFileName($Destination))) -Force
    }
    $temporary = "$Destination.new"
    try {
        [System.IO.File]::Copy($Source, $temporary, $true)
        if ((Get-Sha256 -Path $temporary) -ne (Get-Sha256 -Path $Source)) {
            throw "Temporary copy verification failed for $Destination."
        }
        Move-Item -LiteralPath $temporary -Destination $Destination -Force
    } finally {
        Remove-Item -LiteralPath $temporary -Force -ErrorAction SilentlyContinue
    }
    Assert-RequiredFile -Path $Destination -Description 'installed runtime file'
}

function Remove-StalePluginCopies {
    param(
        [Parameter(Mandatory)][string] $PluginsDirectory,
        [Parameter(Mandatory)][string[]] $Patterns,
        [Parameter(Mandatory)][AllowEmptyCollection()][string[]] $Keep,
        [Parameter(Mandatory)][string] $BackupDirectory
    )
    $pluginsRoot = [System.IO.Path]::GetFullPath(
        $PluginsDirectory).TrimEnd('\')
    $kept = $Keep | ForEach-Object {
        [System.IO.Path]::GetFullPath($_)
    }
    foreach ($pattern in $Patterns) {
        foreach ($file in Get-ChildItem -LiteralPath $pluginsRoot -File -Filter $pattern) {
            $resolved = [System.IO.Path]::GetFullPath($file.FullName)
            if ([System.IO.Path]::GetDirectoryName($resolved).TrimEnd('\') -ne
                    $pluginsRoot) {
                throw "Refusing to remove a plugin outside $pluginsRoot."
            }
            if ($kept -notcontains $resolved) {
                New-Item -ItemType Directory -Path $BackupDirectory -Force |
                        Out-Null
                Copy-Item -LiteralPath $resolved -Destination (
                    Join-Path $BackupDirectory $file.Name) -Force
                Remove-Item -LiteralPath $resolved -Force
                Write-Host "Backed up and removed stale plugin: $($file.Name)"
            }
        }
    }
}

function Install-PinnedPlugin {
    param(
        [Parameter(Mandatory)][string] $DisplayName,
        [Parameter(Mandatory)][string] $FileName,
        [Parameter(Mandatory)][string] $DownloadUrl,
        [Parameter(Mandatory)][string] $Sha256,
        [Parameter(Mandatory)][string] $Target,
        [Parameter(Mandatory)][string] $ExpectedPluginName,
        [Parameter(Mandatory)][string] $CacheDirectory,
        [Parameter(Mandatory)][string] $BackupDirectory
    )
    if (Test-Path -LiteralPath $Target -PathType Leaf) {
        if ((Get-Sha256 -Path $Target) -eq $Sha256.ToLowerInvariant()) {
            Assert-PluginJar -JarPath $Target -ExpectedPluginName $ExpectedPluginName
            Write-Host "$DisplayName is already installed and verified."
            return
        }
    }
    New-Item -ItemType Directory -Path $CacheDirectory -Force | Out-Null
    $download = Join-Path $CacheDirectory "$FileName.download"
    try {
        Invoke-WebRequest -UseBasicParsing -Headers @{
            'User-Agent' = 'AnnihilationDeployment/2.0'
        } -Uri $DownloadUrl -OutFile $download
        if ((Get-Sha256 -Path $download) -ne $Sha256.ToLowerInvariant()) {
            throw "$DisplayName failed SHA-256 verification."
        }
        Assert-PluginJar -JarPath $download -ExpectedPluginName $ExpectedPluginName
        Copy-FileAtomically -Source $download -Destination $Target `
            -BackupDirectory $BackupDirectory
    } finally {
        Remove-Item -LiteralPath $download -Force -ErrorAction SilentlyContinue
    }
    Write-Host "Installed verified $FileName."
}

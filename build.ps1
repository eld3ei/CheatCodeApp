# CheatCodeApp 一键构建脚本
# 流程：定位 JDK / Maven -> mvn package (可执行 jar) -> jpackage 生成免安装 exe
[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

function Write-Step([string]$message) {
    Write-Host "==> $message" -ForegroundColor Cyan
}

function Test-Jdk([string]$path) {
    if ([string]::IsNullOrWhiteSpace($path)) { return $false }
    if (-not (Test-Path (Join-Path $path 'bin\javac.exe'))) { return $false }
    if (-not (Test-Path (Join-Path $path 'bin\jpackage.exe'))) { return $false }
    # jpackage 需要完整的 jmods 才能生成自带 JRE 的运行时，缺失时会产出无法启动的 exe
    $jmodsDir = Join-Path $path 'jmods'
    if (-not (Test-Path $jmodsDir)) { return $false }
    return (Get-ChildItem $jmodsDir -Filter '*.jmod' -ErrorAction SilentlyContinue | Measure-Object).Count -gt 0
}

function Get-JdkFeatureVersion([string]$path) {
    $releaseFile = Join-Path $path 'release'
    if (Test-Path $releaseFile) {
        $line = Select-String -Path $releaseFile -Pattern '^JAVA_VERSION="?([0-9]+)' | Select-Object -First 1
        if ($line) { return [int]$line.Matches[0].Groups[1].Value }
    }
    return 0
}

function Resolve-Jdk {
    $candidates = New-Object System.Collections.Generic.List[string]
    if ($env:JAVA_HOME) { $candidates.Add($env:JAVA_HOME) }

    $globs = @(
        "$env:ProgramFiles\Java\jdk*",
        "$env:ProgramFiles\Eclipse Adoptium\jdk*",
        "$env:ProgramFiles\Microsoft\jdk*",
        "$env:ProgramFiles\Amazon Corretto\jdk*",
        "$env:ProgramFiles\Zulu\zulu*",
        "${env:ProgramFiles(x86)}\Java\jdk*",
        "$env:LOCALAPPDATA\Programs\Eclipse Adoptium\jdk*",
        "$env:USERPROFILE\.jdks\*",
        "D:\Data\.jdks\*",
        "$env:ProgramFiles\JetBrains\*\jbr",
        "${env:ProgramFiles(x86)}\JetBrains\*\jbr",
        "$env:ProgramFiles\Android Studio\jbr",
        "D:\Program Files\Dev\*\jbr",
        "D:\Program Files\*\jbr"
    )
    foreach ($glob in $globs) {
        Get-ChildItem $glob -Directory -ErrorAction SilentlyContinue |
            Sort-Object Name -Descending |
            ForEach-Object { $candidates.Add($_.FullName) }
    }

    $valid = @()
    foreach ($candidate in ($candidates | Select-Object -Unique)) {
        if (-not (Test-Jdk $candidate)) { continue }
        $feature = Get-JdkFeatureVersion $candidate
        if ($feature -ge 17) {
            $valid += [pscustomobject]@{ Path = $candidate; Version = $feature }
        }
    }
    if ($valid.Count -gt 0) {
        return ($valid | Sort-Object Version -Descending | Select-Object -First 1).Path
    }
    throw "未找到 JDK 17 及以上版本（需要包含 javac 和 jpackage）。请安装 JDK 17+ 并设置 JAVA_HOME。"
}

function Resolve-Maven {
    $wrapper = Join-Path $root 'mvnw.cmd'
    if (Test-Path $wrapper) { return $wrapper }
    $command = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    if ($command) { return $command.Source }
    $cached = Get-ChildItem "$env:USERPROFILE\.m2\wrapper\dists\apache-maven-*\*\apache-maven-*\bin\mvn.cmd" `
        -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($cached) { return $cached.FullName }
    throw "未找到 Maven。请安装 Maven 或保留项目中的 mvnw.cmd。"
}

function Get-ProjectVersion {
    $pomPath = Join-Path $root 'pom.xml'
    $pomText = [System.IO.File]::ReadAllText($pomPath, [System.Text.Encoding]::UTF8)
    if ($pomText -match '<version>\s*([^<\s]+)\s*</version>') {
        return $Matches[1]
    }
    throw "无法从 pom.xml 读取项目版本"
}

$jdk = Resolve-Jdk
$maven = Resolve-Maven
$version = Get-ProjectVersion
$env:JAVA_HOME = $jdk
$env:Path = (Join-Path $jdk 'bin') + ';' + $env:Path

Write-Step "使用 JDK: $jdk"
Write-Step "使用 Maven: $maven"
Write-Step "项目版本: $version"

Write-Step "清理并编译打包 (mvn clean package)"
& $maven -B -q clean package
if ($LASTEXITCODE -ne 0) {
    throw "Maven 构建失败，退出码 $LASTEXITCODE"
}

$jar = Join-Path $root 'target\CheatCodeApp.jar'
if (-not (Test-Path $jar)) {
    throw "未生成可执行 jar: $jar"
}

$staging = Join-Path $root 'target\dist-input'
if (Test-Path $staging) { Remove-Item $staging -Recurse -Force }
New-Item -ItemType Directory -Path $staging | Out-Null
Copy-Item $jar $staging

$dist = Join-Path $root 'dist'
$appImage = Join-Path $dist 'CheatCodeApp'
if (Test-Path $appImage) { Remove-Item $appImage -Recurse -Force }
New-Item -ItemType Directory -Path $dist -Force | Out-Null

Write-Step "生成免安装可执行程序 (jpackage app-image)"
& (Join-Path $jdk 'bin\jpackage.exe') `
    --type app-image `
    --name CheatCodeApp `
    --app-version $version `
    --vendor eld3ei `
    --description "全局键盘触发的快捷命令工具" `
    --input $staging `
    --main-jar 'CheatCodeApp.jar' `
    --main-class 'org.eld3ei.CheatCodeApp' `
    --dest $dist `
    --icon (Join-Path $root 'src\main\resources\icon\icon.ico') `
    --java-options "-Dfile.encoding=UTF-8" `
    --add-modules "java.base,java.desktop,java.logging,java.prefs,java.naming,jdk.unsupported,jdk.accessibility"
if ($LASTEXITCODE -ne 0) {
    throw "jpackage 执行失败，退出码 $LASTEXITCODE"
}

$exe = Join-Path $appImage 'CheatCodeApp.exe'
if (-not (Test-Path $exe)) {
    throw "未生成可执行文件: $exe"
}
if (-not (Test-Path (Join-Path $appImage 'runtime\bin\server\jvm.dll')) -or
    -not (Test-Path (Join-Path $appImage 'runtime\lib\modules'))) {
    throw "jpackage 生成的运行时缺少 JVM，请确认使用的 JDK 带有完整的 jmods 目录。"
}

Write-Host ""
Write-Host "构建完成" -ForegroundColor Green
Write-Host "  可执行文件: $exe"
Write-Host "  可执行 jar: $jar"
Write-Host "  用户配置  : $env:APPDATA\CheatCodeApp\config.properties"
Write-Host ""
Write-Host "双击 CheatCodeApp.exe 即可运行；如需桌面快捷方式，右键 exe -> 发送到 -> 桌面快捷方式。"
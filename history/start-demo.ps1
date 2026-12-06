[CmdletBinding()]
param(
    [switch]$SkipBuild,
    [switch]$NoBrowser,
    # 没有 RabbitMQ 或只想快速看页面时，显式使用进程内 MQ
    [switch]$MemoryMq
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendDir = Join-Path $root 'backend'
$frontendDir = Join-Path $root 'frontend'
$scriptsDir = Join-Path $root 'scripts'
$backendPort = 8080
$frontendPort = 5174
$loginUrl = "http://127.0.0.1:$frontendPort/login"
$logDir = Join-Path $env:TEMP 'TeamCollab\logs'
New-Item -ItemType Directory -Path $logDir -Force | Out-Null

function Resolve-Tool {
    param([string]$Name, [string]$Fallback = '')
    $command = Get-Command $Name -ErrorAction SilentlyContinue
    if ($command) {
        return $command.Source
    }
    if ($Fallback -and (Test-Path -LiteralPath $Fallback)) {
        return $Fallback
    }
    throw "找不到命令 $Name，请先安装或加入 PATH。"
}

function Test-ListenPort {
    param([int]$Port)
    return [bool](Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue)
}

function Wait-ListenPort {
    param([int]$Port, [int]$Seconds = 20)
    $deadline = (Get-Date).AddSeconds($Seconds)
    while ((Get-Date) -lt $deadline) {
        if (Test-ListenPort -Port $Port) {
            return $true
        }
        Start-Sleep -Milliseconds 500
    }
    return $false
}

function Wait-Http {
    param([string]$Url, [int]$Seconds = 90)
    $deadline = (Get-Date).AddSeconds($Seconds)
    while ((Get-Date) -lt $deadline) {
        try {
            $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 3
            if ($response.StatusCode -eq 200) {
                return $true
            }
        } catch {
            # 启动期间连接拒绝属于正常状态，继续等待。
        }
        Start-Sleep -Seconds 1
    }
    return $false
}

function Stop-ProjectProcesses {
    $processes = Get-CimInstance Win32_Process -ErrorAction SilentlyContinue | Where-Object {
        ($_.Name -eq 'java.exe' -or $_.Name -eq 'node.exe') -and
        $_.CommandLine -and $_.CommandLine.IndexOf($root, [System.StringComparison]::OrdinalIgnoreCase) -ge 0
    }
    foreach ($process in $processes) {
        Stop-Process -Id $process.ProcessId -Force -ErrorAction SilentlyContinue
    }
    if ($processes) {
        Start-Sleep -Seconds 2
    }
}

Write-Output '[1/6] 停止本项目的旧前后端进程（不影响其他项目）…'
Stop-ProjectProcesses
foreach ($port in @($backendPort, $frontendPort)) {
    if (Test-ListenPort -Port $port) {
        throw "端口 $port 仍被其他进程占用，请更换端口或先停止对应进程。"
    }
}

Write-Output '[2/6] 检查 MySQL 与 Redis…'
$mysql = Resolve-Tool 'mysql.exe' 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
if (-not (Test-ListenPort -Port 3306)) {
    $mysqlService = Get-Service -Name 'MySQL80' -ErrorAction SilentlyContinue
    if ($mysqlService) {
        Start-Service -Name 'MySQL80'
    }
    if (-not (Wait-ListenPort -Port 3306)) {
        throw 'MySQL 3306 未启动。'
    }
}
$dbUser = if ($env:DB_USERNAME) { $env:DB_USERNAME } else { 'root' }
$dbPassword = if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { '123456' }
# 通过环境变量传密码，避免 MySQL 的命令行密码警告被 PowerShell 5.1 当成异常。
$env:MYSQL_PWD = $dbPassword
& $mysql -h 127.0.0.1 -P 3306 -u $dbUser --connect-timeout=3 -N -e 'SELECT 1' 2>$null | Out-Null
$mysqlExit = $LASTEXITCODE
Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
if ($mysqlExit -ne 0) {
    throw 'MySQL 已启动，但数据库账号无法登录；请通过 DB_USERNAME / DB_PASSWORD 环境变量指定。'
}

$redisCli = Resolve-Tool 'redis-cli.exe' 'D:\Develop\Redis\redis-cli.exe'
if (-not (Test-ListenPort -Port 6379)) {
    $redisServer = Resolve-Tool 'redis-server.exe' 'D:\Develop\Redis\redis-server.exe'
    $redisConfig = Join-Path (Split-Path -Parent $redisServer) 'redis.windows.conf'
    $redisArgs = if (Test-Path -LiteralPath $redisConfig) { @($redisConfig) } else { @('--port', '6379') }
    Start-Process -FilePath $redisServer -ArgumentList $redisArgs -WindowStyle Hidden | Out-Null
    if (-not (Wait-ListenPort -Port 6379)) {
        throw 'Redis 6379 未启动。'
    }
}
& $redisCli -h 127.0.0.1 -p 6379 ping 2>$null | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw 'Redis 6379 无法连接。'
}

$jar = Join-Path $backendDir 'teamcollab-service\target\teamcollab-service-0.0.1-SNAPSHOT.jar'

# RabbitMQ：默认接本机真实实例；启动失败时降级为进程内 MQ，保证页面能打开。
$useRabbit = -not $MemoryMq
if ($useRabbit) {
    Write-Output '[3/6] 检查 RabbitMQ…'
    try {
        & (Join-Path $scriptsDir 'start-rabbitmq.ps1') -TimeoutSeconds 45 | Out-Host
        if (-not (Test-ListenPort -Port 5672)) {
            throw 'RabbitMQ 5672 未监听。'
        }
    } catch {
        Write-Warning "RabbitMQ 不可用，降级为进程内 MQ：$($_.Exception.Message)"
        $useRabbit = $false
    }
} else {
    Write-Output '[3/6] 按参数跳过 RabbitMQ，使用进程内 MQ…'
}

if (-not $SkipBuild) {
    Write-Output '[4/6] 构建后端（跳过测试）…'
    $maven = Resolve-Tool 'mvn.cmd' 'mvn'
    & $maven -q -f (Join-Path $backendDir 'pom.xml') -pl teamcollab-service -am -DskipTests package
    if ($LASTEXITCODE -ne 0) {
        throw '后端构建失败。'
    }
} else {
    Write-Output '[4/6] 按参数跳过后端构建…'
}
if (-not (Test-Path -LiteralPath $jar)) {
    throw "找不到后端可执行包：$jar"
}
if (-not (Test-Path -LiteralPath (Join-Path $frontendDir 'node_modules'))) {
    Write-Output '首次运行：安装前端依赖…'
    $npmForInstall = Resolve-Tool 'npm.cmd'
    & $npmForInstall --prefix $frontendDir ci
    if ($LASTEXITCODE -ne 0) {
        throw '前端依赖安装失败。'
    }
}

Write-Output '[5/6] 启动后端 8080 与前端 5174…'
$java = if ($env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    Join-Path $env:JAVA_HOME 'bin\java.exe'
} else {
    Resolve-Tool 'java.exe' 'D:\Develop\Java\jdk17\bin\java.exe'
}
$env:DB_USERNAME = $dbUser
$env:DB_PASSWORD = $dbPassword
if ($useRabbit) {
    $env:MQ_MODE = 'rabbit'
    $env:MQ_LISTENER_ENABLED = 'true'
    $env:MQ_HOST = '127.0.0.1'
    $env:MQ_PORT = '5672'
    $env:MQ_USERNAME = if ($env:MQ_USERNAME) { $env:MQ_USERNAME } else { 'teamcollab' }
    $env:MQ_PASSWORD = if ($env:MQ_PASSWORD) { $env:MQ_PASSWORD } else { 'TeamCollab@2026' }
    $env:MQ_HEALTH_ENABLED = 'true'
} else {
    $env:MQ_MODE = 'memory'
    $env:MQ_LISTENER_ENABLED = 'false'
    $env:MQ_HEALTH_ENABLED = 'false'
}
Start-Process -FilePath $java -ArgumentList @('-jar', ('"{0}"' -f $jar)) `
    -WorkingDirectory $root -WindowStyle Hidden `
    -RedirectStandardOutput (Join-Path $logDir 'backend.out.log') `
    -RedirectStandardError (Join-Path $logDir 'backend.err.log') | Out-Null

$npm = Resolve-Tool 'npm.cmd'
Start-Process -FilePath $npm -ArgumentList @(
    '--prefix', ('"{0}"' -f $frontendDir), 'run', 'dev', '--',
    '--host', '127.0.0.1', '--port', "$frontendPort", '--strictPort'
) -WorkingDirectory $root -WindowStyle Hidden `
    -RedirectStandardOutput (Join-Path $logDir 'frontend.out.log') `
    -RedirectStandardError (Join-Path $logDir 'frontend.err.log') | Out-Null

if (-not (Wait-Http -Url "http://127.0.0.1:$backendPort/actuator/health" -Seconds 90)) {
    throw "后端健康检查失败，请查看 $logDir\backend.err.log"
}
if (-not (Wait-Http -Url $loginUrl -Seconds 30)) {
    throw "前端启动失败，请查看 $logDir\frontend.err.log"
}

Write-Output '[6/6] 项目已就绪。'
Write-Output "前端登录：$loginUrl"
Write-Output '后端健康：http://127.0.0.1:8080/actuator/health'
if ($useRabbit) {
    Write-Output '消息队列：RabbitMQ 5672 / Management http://127.0.0.1:15672（teamcollab / TeamCollab@2026）'
} else {
    Write-Output '消息队列：进程内 memory 模式（未连接 RabbitMQ）'
}
Write-Output "运行日志：$logDir"
if (-not $NoBrowser) {
    Start-Process $loginUrl
}

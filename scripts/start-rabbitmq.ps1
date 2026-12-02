# 启动本机原生 RabbitMQ（不是 Windows 服务，当前用户无管理员权限时使用）
# 目录约定：D:\Develop\RabbitMQ\{erlang, rabbitmq_server-4.4.1, etc, data, logs}
[CmdletBinding()]
param(
    [int]$TimeoutSeconds = 60
)

$ErrorActionPreference = 'Stop'
$rabbitRoot = if ($env:RABBITMQ_ROOT) { $env:RABBITMQ_ROOT } else { 'D:\Develop\RabbitMQ' }
$serverHome = Join-Path $rabbitRoot 'rabbitmq_server-4.4.1'
$serverBat = Join-Path $serverHome 'sbin\rabbitmq-server.bat'

function Test-Port {
    param([int]$Port)
    return [bool](Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue)
}

if (Test-Port 5672) {
    Write-Output 'RabbitMQ 已在运行（5672 已监听）。'
    exit 0
}

if (-not (Test-Path -LiteralPath $serverBat)) {
    throw "找不到 RabbitMQ 启动脚本：$serverBat。请先安装到 $rabbitRoot。"
}

# 配置、数据、日志都固定在 D:\Develop\RabbitMQ 下，避免落到 C:\Users\...\AppData
$env:RABBITMQ_BASE = $rabbitRoot
$env:ERLANG_HOME = Join-Path $rabbitRoot 'erlang'
$env:RABBITMQ_CONFIG_FILE = Join-Path $rabbitRoot 'etc\rabbitmq.conf'
$env:RABBITMQ_MNESIA_BASE = Join-Path $rabbitRoot 'data\db'
$env:RABBITMQ_ENABLED_PLUGINS_FILE = Join-Path $rabbitRoot 'data\enabled_plugins'
$env:RABBITMQ_LOG_BASE = Join-Path $rabbitRoot 'logs'

Start-Process -FilePath 'cmd.exe' `
    -ArgumentList @('/c', ('"{0}"' -f $serverBat)) `
    -WindowStyle Hidden | Out-Null

$deadline = (Get-Date).AddSeconds($TimeoutSeconds)
while ((Get-Date) -lt $deadline) {
    if (Test-Port 5672) {
        Write-Output 'RabbitMQ 已启动：5672（AMQP）/ 15672（Management）。'
        exit 0
    }
    Start-Sleep -Milliseconds 500
}

throw "RabbitMQ 在 $TimeoutSeconds 秒内未监听 5672，请查看 $rabbitRoot\logs\server.err.log。"

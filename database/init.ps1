param(
    [string]$HostName = "127.0.0.1",
    [int]$Port = 3306,
    [string]$User = "root",
    [string]$Password = "123456"
)

$ErrorActionPreference = "Stop"
$mysqlCmd = Get-Command mysql -ErrorAction SilentlyContinue
if ($null -eq $mysqlCmd) {
    Write-Host "mysql client not found. Install MySQL 8 or use Docker Compose." -ForegroundColor Red
    exit 1
}

$files = Get-ChildItem -Path $PSScriptRoot -Filter "*.sql" | Sort-Object Name
foreach ($file in $files) {
    Write-Host ("Running " + $file.Name + " ...") -ForegroundColor Cyan
    & $mysqlCmd.Source -h $HostName -P $Port -u $User "-p$Password" --default-character-set=utf8mb4 -e "source $($file.FullName)"
    if ($LASTEXITCODE -ne 0) {
        Write-Host ("Failed: " + $file.Name) -ForegroundColor Red
        exit $LASTEXITCODE
    }
}
Write-Host "All SQL files executed." -ForegroundColor Green

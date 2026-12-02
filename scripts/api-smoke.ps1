#requires -Version 5.1
<#
.SYNOPSIS
  TeamCollab API smoke test: log in as every demo role and walk the endpoints
  each visible page calls. Fails on any unexpected status code.

.DESCRIPTION
  Requires the backend on http://localhost:8080 and the demo database.
  Exit code 0 = all checks passed; 1 = at least one unexpected status.
#>
[CmdletBinding()]
param(
    [string]$BaseUrl = 'http://localhost:8080',
    [string]$Password = 'TeamCollab@2026'
)

$ErrorActionPreference = 'Stop'
$script:passed = 0
$script:failed = 0
$script:results = New-Object System.Collections.ArrayList

function Add-Result {
    param([string]$Name, [bool]$Ok, [string]$Detail)
    if ($Ok) {
        $script:passed++
    } else {
        $script:failed++
    }
    [void]$script:results.Add([pscustomobject]@{
        Result = if ($Ok) { 'PASS' } else { 'FAIL' }
        Check  = $Name
        Detail = $Detail
    })
}

function Invoke-Login {
    param([string]$Account, [string]$PrincipalType)
    $body = @{
        account       = $Account
        password      = $Password
        principalType = $PrincipalType
        loginType     = 'PASSWORD'
    } | ConvertTo-Json
    try {
        $response = Invoke-WebRequest -UseBasicParsing -Method Post -Uri "$BaseUrl/api/sessions" `
            -ContentType 'application/json' -Body $body
        return $response.Content | ConvertFrom-Json
    } catch {
        throw "Login failed for $Account : $($_.Exception.Message)"
    }
}

function Invoke-Api {
    param([string]$Path, [string]$Token, [string]$TenantId, [string]$ProjectId)
    $headers = @{ Authorization = "Bearer $Token" }
    if ($TenantId) { $headers['X-Tenant-Id'] = $TenantId }
    if ($ProjectId) { $headers['X-Project-Id'] = $ProjectId }
    $watch = [System.Diagnostics.Stopwatch]::StartNew()
    try {
        $response = Invoke-WebRequest -UseBasicParsing -Uri "$BaseUrl$Path" -Headers $headers
        $status = [int]$response.StatusCode
        $body = $response.Content
    } catch {
        $status = [int]$_.Exception.Response.StatusCode
        $stream = $_.Exception.Response.GetResponseStream()
        $reader = New-Object System.IO.StreamReader($stream)
        $body = $reader.ReadToEnd()
    }
    $watch.Stop()
    [pscustomobject]@{ Status = $status; Body = $body; Ms = $watch.ElapsedMilliseconds }
}

function Check-Get {
    param(
        [string]$Name,
        [string]$Path,
        [string]$Token,
        [string]$TenantId,
        [string]$ProjectId,
        [int[]]$Expected = @(200)
    )
    $result = Invoke-Api -Path $Path -Token $Token -TenantId $TenantId -ProjectId $ProjectId
    $ok = $Expected -contains $result.Status
    Add-Result $Name $ok ("{0} -> {1} ({2} ms)" -f $Path, $result.Status, $result.Ms)
}

function Check-NotEmpty {
    param([string]$Name, [string]$Path, [string]$Token, [string]$TenantId)
    $result = Invoke-Api -Path $Path -Token $Token -TenantId $TenantId
    $ok = $result.Status -eq 200
    $detail = "HTTP $($result.Status)"
    if ($ok) {
        try {
            $json = $result.Body | ConvertFrom-Json
            if ($json -is [array]) {
                $count = $json.Count
            } elseif ($null -ne $json.total) {
                $count = [int]$json.total
            } elseif ($null -ne $json.items) {
                $count = $json.items.Count
            } else {
                $count = 1
            }
            $ok = $count -gt 0
            $detail = "HTTP 200, count=$count"
        } catch {
            $ok = $false
            $detail = 'HTTP 200 but body is not valid JSON'
        }
    }
    Add-Result $Name $ok ("{0} ({1})" -f $Path, $detail)
}

Write-Output "== TeamCollab API smoke: $BaseUrl =="

# 1. Health
try {
    $health = Invoke-RestMethod -Uri "$BaseUrl/actuator/health" -TimeoutSec 5
    Add-Result 'actuator health' ($health.status -eq 'UP') "status=$($health.status)"
} catch {
    Add-Result 'actuator health' $false $_.Exception.Message
}

# 2. Six demo accounts can log in
$owner = $null
$admin = $null
$member = $null
$viewer = $null
$support = $null
$tenantAdmin = $null
try {
    $owner = Invoke-Login 'lin.zhiyuan@xingzhou.com' 'TENANT_MEMBER'
    Add-Result 'login owner' ([bool]$owner.accessToken) 'token issued'
} catch { Add-Result 'login owner' $false $_.Exception.Message }
try {
    $tenantAdmin = Invoke-Login 'zhou.yuan@xingzhou.com' 'TENANT_MEMBER'
    Add-Result 'login team admin' ([bool]$tenantAdmin.accessToken) 'token issued'
} catch { Add-Result 'login team admin' $false $_.Exception.Message }
try {
    $member = Invoke-Login 'chen.fang@xingzhou.com' 'TENANT_MEMBER'
    Add-Result 'login member' ([bool]$member.accessToken) 'token issued'
} catch { Add-Result 'login member' $false $_.Exception.Message }
try {
    $viewer = Invoke-Login 'gu.yan@xingzhou.com' 'TENANT_MEMBER'
    Add-Result 'login viewer' ([bool]$viewer.accessToken) 'token issued'
} catch { Add-Result 'login viewer' $false $_.Exception.Message }
try {
    $admin = Invoke-Login 'admin' 'PLATFORM_ADMIN'
    Add-Result 'login platform super' ([bool]$admin.accessToken) 'token issued'
} catch { Add-Result 'login platform super' $false $_.Exception.Message }
try {
    $support = Invoke-Login 'support' 'PLATFORM_ADMIN'
    Add-Result 'login platform support' ([bool]$support.accessToken) 'token issued'
} catch { Add-Result 'login platform support' $false $_.Exception.Message }

# 3. Wrong password must be rejected
$badBody = @{ account = 'lin.zhiyuan@xingzhou.com'; password = 'wrong-password'; principalType = 'TENANT_MEMBER'; loginType = 'PASSWORD' } | ConvertTo-Json
$badStatus = 0
try {
    Invoke-WebRequest -UseBasicParsing -Method Post -Uri "$BaseUrl/api/sessions" -ContentType 'application/json' -Body $badBody | Out-Null
} catch {
    $badStatus = [int]$_.Exception.Response.StatusCode
}
Add-Result 'wrong password rejected' ($badStatus -eq 401) "HTTP $badStatus"

if (-not $owner -or -not $admin) {
    $script:results | Format-Table -AutoSize | Out-String | Write-Output
    Write-Output "PASS=$script:passed FAIL=$script:failed"
    exit 1
}

$tenant = '1'
$ownerToken = $owner.accessToken
$adminToken = $admin.accessToken

# 4. Refresh token
$refreshBody = @{ refreshToken = $owner.refreshToken } | ConvertTo-Json
$refreshOk = $false
try {
    $refreshed = Invoke-RestMethod -Method Put -Uri "$BaseUrl/api/sessions/current" -ContentType 'application/json' -Body $refreshBody
    $refreshOk = [bool]$refreshed.accessToken
} catch { $refreshOk = $false }
Add-Result 'refresh access token' $refreshOk 'PUT /api/sessions/current'

# 5. Cross-tenant header must be rejected
$cross = Invoke-Api -Path '/api/users/me' -Token $ownerToken -TenantId '2'
Add-Result 'cross-tenant header rejected' ($cross.Status -eq 403) "X-Tenant-Id: 2 -> HTTP $($cross.Status)"

# 6. Owner: every endpoint behind visible team pages
Check-Get 'owner profile' '/api/users/me' $ownerToken $tenant
Check-Get 'owner teams' '/api/users/me/teams' $ownerToken $tenant
Check-Get 'owner permissions' '/api/users/me/permissions' $ownerToken $tenant
Check-Get 'owner menus' '/api/users/me/menus' $ownerToken $tenant
Check-Get 'owner sessions' '/api/sessions' $ownerToken $tenant
Check-Get 'owner tasks' '/api/users/me/tasks' $ownerToken $tenant
Check-Get 'owner verifications' '/api/users/me/task-verifications' $ownerToken $tenant
Check-Get 'owner notices' '/api/notices?page=1&size=20' $ownerToken $tenant
Check-Get 'owner unread' '/api/notices/unread-count' $ownerToken $tenant
Check-Get 'owner projects' '/api/projects' $ownerToken $tenant
Check-Get 'owner workbench report' '/api/reports/workbench' $ownerToken $tenant
Check-Get 'owner team detail' '/api/teams/1' $ownerToken $tenant
Check-Get 'owner team members' '/api/teams/1/members' $ownerToken $tenant
Check-Get 'owner tenant roles' '/api/tenant/roles' $ownerToken $tenant
Check-Get 'owner tenant permission catalog' '/api/tenant/permissions' $ownerToken $tenant
Check-Get 'owner tenant menus' '/api/tenant/menus' $ownerToken $tenant
Check-Get 'owner project rbac' '/api/projects/1/rbac' $ownerToken $tenant
Check-Get 'owner project tasks' '/api/projects/1/tasks?limit=100' $ownerToken $tenant '1'
Check-Get 'owner project channels' '/api/projects/1/channels' $ownerToken $tenant '1'
Check-Get 'owner project members' '/api/projects/1/members' $ownerToken $tenant '1'
Check-Get 'owner audit logs' '/api/audit-logs' $ownerToken $tenant
Check-Get 'owner exports' '/api/exports' $ownerToken $tenant
Check-Get 'owner billing plans' '/api/billing/plans' $ownerToken $tenant
Check-Get 'owner subscription' '/api/billing/subscription' $ownerToken $tenant
Check-Get 'owner subscription history' '/api/billing/subscription/history?limit=5' $ownerToken $tenant
Check-Get 'owner orders' '/api/billing/orders?page=1&size=20' $ownerToken $tenant
Check-Get 'owner refunds' '/api/billing/refunds?page=1&size=20' $ownerToken $tenant
Check-Get 'owner tickets' '/api/support/tickets?page=1&size=20' $ownerToken $tenant
Check-Get 'owner support grants' '/api/support/grants?page=1&size=20' $ownerToken $tenant
Check-Get 'owner project templates' '/api/project-templates' $ownerToken $tenant
Check-Get 'owner project applications' '/api/project-applications' $ownerToken $tenant
Check-NotEmpty 'owner projects not empty' '/api/projects' $ownerToken $tenant
Check-NotEmpty 'owner workbench not empty' '/api/reports/workbench' $ownerToken $tenant

# 7. Team admin / member / viewer: page entry endpoints
foreach ($role in @(
    @{ Name = 'team admin'; Token = $tenantAdmin.accessToken; Paths = @('/api/users/me', '/api/users/me/menus', '/api/projects', '/api/users/me/tasks', '/api/reports/workbench', '/api/billing/subscription', '/api/audit-logs') },
    @{ Name = 'member'; Token = $member.accessToken; Paths = @('/api/users/me', '/api/users/me/menus', '/api/projects', '/api/users/me/tasks', '/api/users/me/task-verifications', '/api/notices?page=1&size=20', '/api/reports/workbench', '/api/support/tickets?page=1&size=20') },
    @{ Name = 'viewer'; Token = $viewer.accessToken; Paths = @('/api/users/me', '/api/users/me/menus', '/api/projects', '/api/users/me/tasks', '/api/notices?page=1&size=20', '/api/reports/workbench') }
)) {
    foreach ($path in $role.Paths) {
        Check-Get ("{0} {1}" -f $role.Name, $path) $path $role.Token $tenant
    }
}

# 8. Platform super: every platform menu page
$platformPaths = @(
    '/api/platform/dashboard',
    '/api/platform/tenants?page=1&size=10',
    '/api/platform/tenant-applies?page=1&size=10',
    '/api/platform/project-templates?page=1&size=10',
    '/api/platform/roles',
    '/api/platform/permissions',
    '/api/platform/menus',
    '/api/platform/admins',
    '/api/platform/plans',
    '/api/platform/refunds?page=1&size=20',
    '/api/platform/orders?page=1&size=20',
    '/api/platform/invoices?page=1&size=20',
    '/api/platform/reconcile/diffs?page=1&size=20',
    '/api/platform/reconcile/open-count',
    '/api/platform/dunning-tasks?page=1&size=20',
    '/api/platform/audit-logs?page=1&size=20',
    '/api/support/tickets/all?page=1&size=20'
)
foreach ($path in $platformPaths) {
    Check-Get ("platform $path") $path $adminToken $null
}
# Cross-tenant ticket list must work without X-Tenant-Id and return data
Check-NotEmpty 'platform tickets not empty' '/api/support/tickets/all?page=1&size=20' $adminToken $null
Check-NotEmpty 'platform plans not empty' '/api/platform/plans' $adminToken $null

# 9. Platform support: limited console
foreach ($path in @('/api/support/tickets/all?page=1&size=20', '/api/platform/plans', '/api/platform/orders?page=1&size=20', '/api/platform/dashboard', '/api/platform/tenants?page=1&size=10', '/api/platform/tenant-applies?page=1&size=10', '/api/platform/project-templates?page=1&size=10')) {
    Check-Get ("support $path") $path $support.accessToken $null
}

# 10. Unauthenticated request must be rejected
$anon = Invoke-Api -Path '/api/projects' -Token ''
Add-Result 'anonymous request rejected' ($anon.Status -eq 401) "HTTP $($anon.Status)"

# 11. Frontend dev server serves the SPA
try {
    $page = Invoke-WebRequest -UseBasicParsing -Uri 'http://127.0.0.1:5174/login' -TimeoutSec 5
    Add-Result 'frontend dev server' ($page.StatusCode -eq 200) 'GET /login -> 200'
} catch {
    Add-Result 'frontend dev server' $false $_.Exception.Message
}

$script:results | Format-Table -AutoSize | Out-String | Write-Output
Write-Output ("PASS={0} FAIL={1}" -f $script:passed, $script:failed)
if ($script:failed -gt 0) { exit 1 }
exit 0

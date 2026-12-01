# 部署验证脚本：轮询 /health，直到应用与数据库都可用或超时
# 用法：powershell -ExecutionPolicy Bypass -File deploy\verify-health.ps1 -Base http://localhost:8080/GamePlayOrder
param(
    [string]$Base = "http://localhost:8080/GamePlayOrder",
    [int]$TimeoutSeconds = 90,
    [int]$IntervalSeconds = 2
)

$url = "$Base/health"
$deadline = (Get-Date).AddSeconds($TimeoutSeconds)
Write-Host "waiting for $url (timeout ${TimeoutSeconds}s) ..."

while ((Get-Date) -lt $deadline) {
    try {
        $resp = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 5
        $body = $resp.Content.Trim()
        Write-Host ("GET {0} -> HTTP {1}" -f $url, $resp.StatusCode)
        Write-Host $body
        if ($body -like "UP*") {
            Write-Host "RESULT: PASS"
            exit 0
        }
    } catch {
        $code = $null
        if ($_.Exception.Response) { $code = [int]$_.Exception.Response.StatusCode }
        if ($code) { Write-Host ("GET {0} -> HTTP {1}" -f $url, $code) }
        else { Write-Host "GET $url -> 连接失败（应用尚未就绪）" }
    }
    Start-Sleep -Seconds $IntervalSeconds
}

Write-Host "RESULT: FAIL（超时，应用或数据库未就绪）"
exit 1

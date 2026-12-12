param(
    [string]$BaseUrl = "http://127.0.0.1:8080"
)

$ErrorActionPreference = "Stop"
Write-Host "1) health" -ForegroundColor Cyan
$health = Invoke-RestMethod -Uri "$BaseUrl/api/health" -TimeoutSec 10
$health | ConvertTo-Json -Compress

Write-Host "2) customer login" -ForegroundColor Cyan
$login = Invoke-RestMethod -Uri "$BaseUrl/api/auth/login" -Method Post `
    -ContentType "application/json" `
    -Body (@{ username = "customer1"; password = "customer123" } | ConvertTo-Json)
$headers = @{ Authorization = "Bearer $($login.token)" }
Write-Host "   customer: $($login.customer.name)"

Write-Host "3) demand list" -ForegroundColor Cyan
$demands = Invoke-RestMethod -Uri "$BaseUrl/api/customer/demands" -Headers $headers
Write-Host "   demands: $($demands.total)"
if ($demands.total -gt 0) {
    $detail = Invoke-RestMethod -Uri "$BaseUrl/api/customer/demands/$($demands.items[0].id)" -Headers $headers
    Write-Host "   first demand: $($detail.demandNo) / $($detail.status)"
    if ($detail.quote) {
        Write-Host "   quote: $($detail.quote.quoteNo) / total $($detail.quote.currentVersion.totalAmount) $($detail.quote.currentVersion.currency)"
    }
}

Write-Host "4) group list" -ForegroundColor Cyan
$groups = Invoke-RestMethod -Uri "$BaseUrl/api/customer/group-buys" -Headers $headers
Write-Host "   groups: $($groups.total)"

Write-Host "5) operator login + workbench" -ForegroundColor Cyan
$op = Invoke-RestMethod -Uri "$BaseUrl/api/auth/login" -Method Post `
    -ContentType "application/json" `
    -Body (@{ username = "operator"; password = "operator123" } | ConvertTo-Json)
$opHeaders = @{ Authorization = "Bearer $($op.token)" }
$workbench = Invoke-RestMethod -Uri "$BaseUrl/api/admin/workbench" -Headers $opHeaders
$workbench | Select-Object pendingInfo, awaitingQuote, acceptedPendingVerification, groupsDue, openExceptions |
    ConvertTo-Json -Compress

Write-Host "SMOKE OK" -ForegroundColor Green

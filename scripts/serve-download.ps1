#requires -Version 5.1
<#
.SYNOPSIS
    Serve the download/ folder over HTTP for local verification on port 8090.

.DESCRIPTION
    A tiny, dependency-free static file server built on System.Net.Sockets.
    It serves download/index.html plus the APK (correct MIME type and download
    filename), so the page and the download link can be checked in a browser:

        powershell -ExecutionPolicy Bypass -File scripts\serve-download.ps1
        start http://localhost:8090/

    It also supports HEAD requests (the page uses one to display the APK size),
    and refuses path traversal. Press Ctrl+C to stop.

.PARAMETER Port
    TCP port. Default 8090 (the backend uses 8080/8081).

.PARAMETER Lan
    Bind 0.0.0.0 instead of 127.0.0.1, so a phone on the same Wi-Fi can open
    http://<this-pc-lan-ip>:8090/ and scan/use the page directly.

.EXAMPLE
    .\scripts\serve-download.ps1
.EXAMPLE
    .\scripts\serve-download.ps1 -Port 8090 -Lan
#>
[CmdletBinding()]
param(
    [int]$Port = 8090,
    [switch]$Lan
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

$repoRoot = Split-Path -Parent $PSScriptRoot
$webRoot = Join-Path $repoRoot 'download'
if (-not (Test-Path (Join-Path $webRoot 'index.html'))) {
    throw "download/index.html not found under $webRoot"
}
$webRootFull = (Resolve-Path $webRoot).Path.TrimEnd('\')

$bindAddress = if ($Lan) { '0.0.0.0' } else { '127.0.0.1' }

$mimeTypes = @{
    '.html' = 'text/html; charset=utf-8'
    '.htm'  = 'text/html; charset=utf-8'
    '.css'  = 'text/css; charset=utf-8'
    '.js'   = 'application/javascript; charset=utf-8'
    '.json' = 'application/json; charset=utf-8'
    '.txt'  = 'text/plain; charset=utf-8'
    '.md'   = 'text/plain; charset=utf-8'
    '.png'  = 'image/png'
    '.jpg'  = 'image/jpeg'
    '.jpeg' = 'image/jpeg'
    '.gif'  = 'image/gif'
    '.svg'  = 'image/svg+xml'
    '.ico'  = 'image/x-icon'
    '.webp' = 'image/webp'
    '.woff' = 'font/woff'
    '.woff2' = 'font/woff2'
    '.apk'  = 'application/vnd.android.package-archive'
    '.zip'  = 'application/zip'
}

function Send-Response {
    param(
        [System.Net.Sockets.NetworkStream]$Stream,
        [int]$StatusCode,
        [string]$Reason,
        [string]$ContentType = 'text/plain; charset=utf-8',
        [byte[]]$Body = @(),
        [hashtable]$ExtraHeaders = @{},
        [bool]$HeadOnly = $false
    )
    $header = New-Object System.Text.StringBuilder
    [void]$header.Append("HTTP/1.1 $StatusCode $Reason`r`n")
    [void]$header.Append("Content-Type: $ContentType`r`n")
    [void]$header.Append("Content-Length: $($Body.Length)`r`n")
    [void]$header.Append("Connection: close`r`n")
    [void]$header.Append("X-Content-Type-Options: nosniff`r`n")
    foreach ($key in $ExtraHeaders.Keys) {
        [void]$header.Append("${key}: $($ExtraHeaders[$key])`r`n")
    }
    [void]$header.Append("`r`n")
    $bytes = [Text.Encoding]::ASCII.GetBytes($header.ToString())
    $Stream.Write($bytes, 0, $bytes.Length)
    if (-not $HeadOnly -and $Body.Length -gt 0) {
        $Stream.Write($Body, 0, $Body.Length)
    }
    $Stream.Flush()
}

$listener = New-Object System.Net.Sockets.TcpListener([Net.IPAddress]::Parse($bindAddress), $Port)
$listener.Start()
$shownHost = if ($Lan) { '<this-pc-lan-ip>' } else { 'localhost' }
Write-Host ''
Write-Host "RiPick download server" -ForegroundColor Cyan
Write-Host "  root : $webRootFull"
Write-Host "  url  : http://${shownHost}:$Port/"
Write-Host '  stop : Ctrl+C'
Write-Host ''

try {
    while ($true) {
        $client = $listener.AcceptTcpClient()
        try {
            $client.ReceiveTimeout = 10000
            $client.SendTimeout = 10000
            $stream = $client.GetStream()
            $reader = New-Object System.IO.StreamReader($stream, [Text.Encoding]::ASCII, $false, 1024, $true)
            $requestLine = $reader.ReadLine()
            if ([string]::IsNullOrWhiteSpace($requestLine)) { continue }
            while ($true) {
                $line = $reader.ReadLine()
                if ($null -eq $line -or $line -eq '') { break }
            }

            $parts = $requestLine -split ' '
            if ($parts.Length -lt 2) { continue }
            $method = $parts[0].ToUpperInvariant()
            $rawPath = $parts[1]
            $queryIndex = $rawPath.IndexOf('?')
            if ($queryIndex -ge 0) { $rawPath = $rawPath.Substring(0, $queryIndex) }
            $urlPath = [Uri]::UnescapeDataString($rawPath)
            if ($urlPath -eq '/' -or $urlPath -eq '') { $urlPath = '/index.html' }
            $relative = $urlPath.TrimStart('/').Replace('/', '\')

            $fullPath = [IO.Path]::GetFullPath((Join-Path $webRootFull $relative))
            if (-not $fullPath.StartsWith($webRootFull + '\', [StringComparison]::OrdinalIgnoreCase)) {
                Send-Response -Stream $stream -StatusCode 403 -Reason 'Forbidden' -Body ([Text.Encoding]::UTF8.GetBytes('403 Forbidden'))
                Write-Host "403 $method $urlPath"
                continue
            }

            $headOnly = ($method -eq 'HEAD')
            if ($method -ne 'GET' -and -not $headOnly) {
                Send-Response -Stream $stream -StatusCode 405 -Reason 'Method Not Allowed' -Body ([Text.Encoding]::UTF8.GetBytes('405 Method Not Allowed'))
                Write-Host "405 $method $urlPath"
                continue
            }

            if (-not (Test-Path -LiteralPath $fullPath -PathType Leaf)) {
                Send-Response -Stream $stream -StatusCode 404 -Reason 'Not Found' -Body ([Text.Encoding]::UTF8.GetBytes('404 Not Found'))
                Write-Host "404 $method $urlPath"
                continue
            }

            $extension = [IO.Path]::GetExtension($fullPath).ToLowerInvariant()
            $contentType = if ($mimeTypes.ContainsKey($extension)) { $mimeTypes[$extension] } else { 'application/octet-stream' }
            $body = [IO.File]::ReadAllBytes($fullPath)
            $headers = @{ 'Cache-Control' = 'no-cache' }
            if ($extension -eq '.apk') {
                $headers['Content-Disposition'] = 'attachment; filename="' + [IO.Path]::GetFileName($fullPath) + '"'
                $headers['Cache-Control'] = 'no-store'
            }
            Send-Response -Stream $stream -StatusCode 200 -Reason 'OK' -ContentType $contentType -Body $body -ExtraHeaders $headers -HeadOnly $headOnly
            Write-Host ("200 {0,-4} {1} ({2:N0} bytes)" -f $method, $urlPath, $body.Length)
        }
        catch {
            Write-Warning "Request failed: $($_.Exception.Message)"
        }
        finally {
            if ($client) { $client.Close() }
        }
    }
}
finally {
    $listener.Stop()
    Write-Host ''
    Write-Host 'Server stopped.'
}

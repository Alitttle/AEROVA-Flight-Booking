$ErrorActionPreference = 'Stop'
$backend = Join-Path $PSScriptRoot 'flight-booking-back'
$frontend = Join-Path $PSScriptRoot 'flight-booking-front'
$demo = Join-Path $PSScriptRoot 'demo'

if (-not (netstat -ano | Select-String '^\s*TCP\s+127\.0\.0\.1:6381\s+.*LISTENING')) {
    $redis = $env:DEMO_REDIS_SERVER
    if (-not $redis) { $redis = (Get-Command redis-server.exe -ErrorAction SilentlyContinue).Source }
    if (-not $redis -or -not (Test-Path -LiteralPath $redis -PathType Leaf)) {
        throw '找不到 Redis。请在 PATH 中加入 redis-server.exe，或用 DEMO_REDIS_SERVER 指定 Redis 可执行文件的路径。'
    }
    Start-Process -FilePath $redis -ArgumentList ('"{0}"' -f (Join-Path $demo 'redis.conf')) `
        -WorkingDirectory $demo -WindowStyle Hidden `
        -RedirectStandardOutput (Join-Path $demo 'redis-start.log') `
        -RedirectStandardError (Join-Path $demo 'redis-error.log')
}

function Test-DemoEndpoint($port) {
    try {
        $response = Invoke-RestMethod "http://127.0.0.1:$port/api/flights/demo" -TimeoutSec 2
        return $response.code -eq 200 -and $null -ne $response.data.date
    } catch {
        return $false
    }
}

if (-not (Test-DemoEndpoint 8081)) {
    $app = Start-Process -FilePath 'cmd.exe' -ArgumentList '/d','/c','mvn.cmd spring-boot:run -Dspring-boot.run.profiles=demo -Dspring-boot.run.jvmArguments=-Duser.timezone=Asia/Shanghai' `
        -WorkingDirectory $backend -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput (Join-Path $backend 'demo-start.log') `
        -RedirectStandardError (Join-Path $backend 'demo-error.log')
    Write-Host "后端启动进程：$($app.Id)"
}

if (-not (netstat -ano | Select-String '^\s*TCP\s+127\.0\.0\.1:5174\s+.*LISTENING')) {
    $ui = Start-Process -FilePath 'cmd.exe' -ArgumentList '/d','/c','npm.cmd run dev -- --mode demo' `
        -WorkingDirectory $frontend -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput (Join-Path $frontend 'demo-start.log') `
        -RedirectStandardError (Join-Path $frontend 'demo-error.log')
    Write-Host "前端启动进程：$($ui.Id)"
}

for ($attempt = 0; $attempt -lt 45; $attempt++) {
    if (Test-DemoEndpoint 5174) {
        Write-Host '演示入口：http://127.0.0.1:5174/'
        exit 0
    }
    if (($app -and $app.HasExited) -or ($ui -and $ui.HasExited)) { break }
    Start-Sleep -Seconds 1
}
throw '演示服务尚未就绪。请查看前后端目录中的 demo-start.log 和 demo-error.log。'

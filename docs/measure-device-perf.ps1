<#
.SYNOPSIS
    Madoiro (v0.1.1-debug) 実機パフォーマンス計測スクリプト（シナリオ①〜⑦）

.DESCRIPTION
    接続された Android 実機に対して adb 経由で以下を計測し、許容目安と照合します:
      - dumpsys meminfo（3回中央値: Total PSS / Java Heap / Native Heap / Graphics / Views / AppContexts）
      - /proc/<pid>/stat と getconf CLK_TCK（10秒間の1コア換算 CPU%）
      - dumpsys gfxinfo（Total frames / Janky frames (%) / 50th, 90th, 95th, 99th percentile ms）

.EXAMPLE
    .\docs\measure-device-perf.ps1
    .\docs\measure-device-perf.ps1 -Scenarios 1,2,4 -OutputMarkdown perf-results.md
    .\docs\measure-device-perf.ps1 -Serial <device-serial>
#>
[CmdletBinding()]
param(
    [string]$Package = 'jp.featlis.madoiro.debug',
    [int[]]$Scenarios = @(1, 2, 3, 4, 5, 6, 7),
    [int]$DurationSeconds = 10,
    [int]$MemSamples = 3,
    [string]$Serial = '',
    [string]$AdbPath = '',
    [string]$OutputMarkdown = '',
    [switch]$NonInteractive
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function Resolve-AdbExecutable {
    param([string]$ExplicitPath)

    if ($ExplicitPath) {
        if (Test-Path -LiteralPath $ExplicitPath) {
            return (Resolve-Path -LiteralPath $ExplicitPath).Path
        }
        throw "指定された AdbPath が見つかりません: $ExplicitPath"
    }

    $cmd = Get-Command adb -ErrorAction SilentlyContinue
    if ($cmd) {
        return $cmd.Source
    }

    $candidates = @()
    if ($env:ANDROID_HOME) {
        $candidates += (Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe')
    }
    if ($env:ANDROID_SDK_ROOT) {
        $candidates += (Join-Path $env:ANDROID_SDK_ROOT 'platform-tools\adb.exe')
    }
    if ($env:LOCALAPPDATA) {
        $candidates += (Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe')
    }

    foreach ($candidate in $candidates) {
        if (Test-Path -LiteralPath $candidate) {
            return $candidate
        }
    }

    throw "adb.exe が見つかりません。PATH を通すか -AdbPath で指定してください。"
}

function Invoke-Adb {
    param(
        [Parameter(Mandatory = $true)]
        [string[]]$Arguments,
        [switch]$AllowFailure
    )

    $allArgs = @()
    if ($script:TargetSerial) {
        $allArgs += @('-s', $script:TargetSerial)
    }
    $allArgs += $Arguments

    $output = & $script:AdbExe @allArgs 2>&1
    $exitCode = $LASTEXITCODE
    if (-not $AllowFailure -and $exitCode -ne 0) {
        $text = ($output | Out-String).Trim()
        throw "adb $($Arguments -join ' ') が終了コード $exitCode で失敗しました: $text"
    }
    return [pscustomobject]@{
        ExitCode = $exitCode
        Lines    = @($output | ForEach-Object { $_.ToString() })
        Text     = ($output | Out-String)
    }
}

function Resolve-TargetDevice {
    param([string]$RequestedSerial)

    $res = & $script:AdbExe devices 2>&1
    if ($LASTEXITCODE -ne 0) {
        throw "adb devices の実行に失敗しました: $($res | Out-String)"
    }

    $online = @()
    foreach ($line in ($res -split "`r?`n")) {
        if ($line -match '^([^\s]+)\s+device(\s|$)') {
            $online += $Matches[1]
        }
    }

    if ($online.Count -eq 0) {
        throw "オンラインの実機/端末が見つかりません。USBデバッグと認証ダイアログを確認してください。"
    }

    if ($RequestedSerial) {
        if ($online -notcontains $RequestedSerial) {
            throw "指定端末 '$RequestedSerial' が見つかりません。接続中: $($online -join ', ')"
        }
        return $RequestedSerial
    }

    if ($online.Count -gt 1) {
        throw "複数端末が接続されています (-Serial で指定してください): $($online -join ', ')"
    }

    return $online[0]
}

function Get-AppPid {
    param([string]$Pkg)

    $res = Invoke-Adb -Arguments @('shell', 'pidof', $Pkg) -AllowFailure
    if ($res.ExitCode -ne 0) {
        return $null
    }
    $tokens = ($res.Text.Trim() -split '\s+') | Where-Object { $_ -match '^\d+$' }
    if ($tokens.Count -gt 0) {
        return $tokens[0]
    }
    return $null
}

function Get-ClkTck {
    $res = Invoke-Adb -Arguments @('shell', 'getconf', 'CLK_TCK') -AllowFailure
    if ($res.ExitCode -eq 0 -and $res.Text.Trim() -match '^\d+$') {
        return [int]$res.Text.Trim()
    }
    return 100
}

function Read-ProcStatTicks {
    param([string]$PidStr)

    if (-not $PidStr) {
        return $null
    }
    $res = Invoke-Adb -Arguments @('shell', 'cat', "/proc/$PidStr/stat") -AllowFailure
    if ($res.ExitCode -ne 0) {
        return $null
    }
    $line = $res.Text.Trim()
    $rparen = $line.LastIndexOf(')')
    if ($rparen -lt 0 -or ($rparen + 2) -ge $line.Length) {
        return $null
    }
    $tail = $line.Substring($rparen + 2).Trim()
    $fields = $tail -split '\s+'
    if ($fields.Count -lt 13) {
        return $null
    }
    # After "(comm) ": state is [0] (field 3); utime is field 14 -> [11], stime is field 15 -> [12].
    return ([int64]$fields[11] + [int64]$fields[12])
}

function Get-MedianValue {
    param([double[]]$Values)

    $valid = @($Values | Where-Object { $null -ne $_ } | Sort-Object)
    if ($valid.Count -eq 0) {
        return $null
    }
    $mid = [int][Math]::Floor($valid.Count / 2)
    if (($valid.Count % 2) -eq 1) {
        return [double]$valid[$mid]
    }
    return ([double]$valid[$mid - 1] + [double]$valid[$mid]) / 2.0
}

function Parse-MemInfoSample {
    param([string]$Text)

    $totalPssKb = $null
    if ($Text -match '(?m)^\s*TOTAL PSS:\s+(\d+)') {
        $totalPssKb = [double]$Matches[1]
    } elseif ($Text -match '(?m)^\s*TOTAL\s+(\d+)') {
        $totalPssKb = [double]$Matches[1]
    }

    $javaHeapKb = if ($Text -match '(?m)^\s*Java Heap:\s+(\d+)') { [double]$Matches[1] } else { $null }
    $nativeHeapKb = if ($Text -match '(?m)^\s*Native Heap:\s+(\d+)') { [double]$Matches[1] } else { $null }
    $graphicsKb = if ($Text -match '(?m)^\s*Graphics:\s+(\d+)') { [double]$Matches[1] } else { $null }
    $views = if ($Text -match '(?m)\bViews:\s+(\d+)') { [double]$Matches[1] } else { $null }
    $appContexts = if ($Text -match '(?m)\bApp\s*Contexts:\s+(\d+)') { [double]$Matches[1] } else { $null }

    return [pscustomobject]@{
        TotalPssKb   = $totalPssKb
        JavaHeapKb   = $javaHeapKb
        NativeHeapKb = $nativeHeapKb
        GraphicsKb   = $graphicsKb
        Views        = $views
        AppContexts  = $appContexts
    }
}

function Measure-MemInfoMedian {
    param(
        [string]$Pkg,
        [int]$Samples
    )

    $samplesList = @()
    for ($i = 1; $i -le $Samples; $i++) {
        $raw = Invoke-Adb -Arguments @('shell', 'dumpsys', 'meminfo', $Pkg)
        $samplesList += (Parse-MemInfoSample -Text $raw.Text)
        if ($i -lt $Samples) {
            Start-Sleep -Seconds 1
        }
    }

    $toMb = {
        param($kb)
        if ($null -eq $kb) { return $null }
        return [Math]::Round($kb / 1024.0, 2)
    }

    $totalPssKbMed = Get-MedianValue ($samplesList | ForEach-Object { $_.TotalPssKb })
    $javaHeapKbMed = Get-MedianValue ($samplesList | ForEach-Object { $_.JavaHeapKb })
    $nativeHeapKbMed = Get-MedianValue ($samplesList | ForEach-Object { $_.NativeHeapKb })
    $graphicsKbMed = Get-MedianValue ($samplesList | ForEach-Object { $_.GraphicsKb })
    $viewsMed = Get-MedianValue ($samplesList | ForEach-Object { $_.Views })
    $contextsMed = Get-MedianValue ($samplesList | ForEach-Object { $_.AppContexts })

    return [pscustomobject]@{
        TotalPssMb   = & $toMb $totalPssKbMed
        JavaHeapMb   = & $toMb $javaHeapKbMed
        NativeHeapMb = & $toMb $nativeHeapKbMed
        GraphicsMb   = & $toMb $graphicsKbMed
        Views        = if ($null -ne $viewsMed) { [int][Math]::Round($viewsMed) } else { $null }
        AppContexts  = if ($null -ne $contextsMed) { [int][Math]::Round($contextsMed) } else { $null }
    }
}

function Parse-GfxInfo {
    param([string]$Text)

    $totalFrames = if ($Text -match 'Total frames rendered:\s*(\d+)') { [int]$Matches[1] } else { $null }
    $jankyFrames = $null
    $jankyPct = $null
    if ($Text -match 'Janky frames:\s*(\d+)\s*\(\s*([0-9.]+)%\)') {
        $jankyFrames = [int]$Matches[1]
        $jankyPct = [double]$Matches[2]
    }
    $p50 = if ($Text -match '50th percentile:\s*(\d+)ms') { [int]$Matches[1] } else { $null }
    $p90 = if ($Text -match '90th percentile:\s*(\d+)ms') { [int]$Matches[1] } else { $null }
    $p95 = if ($Text -match '95th percentile:\s*(\d+)ms') { [int]$Matches[1] } else { $null }
    $p99 = if ($Text -match '99th percentile:\s*(\d+)ms') { [int]$Matches[1] } else { $null }

    return [pscustomobject]@{
        TotalFrames = $totalFrames
        JankyFrames = $jankyFrames
        JankyPct    = $jankyPct
        P50Ms       = $p50
        P90Ms       = $p90
        P95Ms       = $p95
        P99Ms       = $p99
    }
}

function Measure-CpuAndGfxWindow {
    param(
        [string]$Pkg,
        [string]$PidStr,
        [int]$ClkTck,
        [int]$WindowSec
    )

    Invoke-Adb -Arguments @('shell', 'dumpsys', 'gfxinfo', $Pkg, 'reset') -AllowFailure | Out-Null
    $t0 = Read-ProcStatTicks -PidStr $PidStr
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    Start-Sleep -Seconds $WindowSec
    $t1 = Read-ProcStatTicks -PidStr $PidStr
    $sw.Stop()

    $elapsed = $sw.Elapsed.TotalSeconds
    $cpuPct = $null
    if ($null -ne $t0 -and $null -ne $t1 -and $elapsed -gt 0.1 -and $ClkTck -gt 0) {
        $deltaTicks = [Math]::Max(0, $t1 - $t0)
        $cpuPct = [Math]::Round(($deltaTicks / ($ClkTck * $elapsed)) * 100.0, 2)
    }

    $gfxRaw = Invoke-Adb -Arguments @('shell', 'dumpsys', 'gfxinfo', $Pkg) -AllowFailure
    $gfx = Parse-GfxInfo -Text $gfxRaw.Text

    return [pscustomobject]@{
        CpuPct = $cpuPct
        Gfx    = $gfx
    }
}

function Format-Val {
    param($Value, [string]$Suffix = '', [string]$FormatStr = '')

    if ($null -eq $Value) {
        return 'N/A'
    }
    if ($FormatStr) {
        return ("{0:$FormatStr}$Suffix" -f $Value)
    }
    return "$Value$Suffix"
}

$scenarioMeta = @{
    1 = @{
        Name        = '① ホーム常駐（静止/なし）'
        Instruction = 'Madoiro ホームを表示し、光の動きを「静止」または「なし」に設定して 3〜5 秒静止してください。'
        PreWaitSec  = 3
    }
    2 = @{
        Name        = '② ホーム常駐（光 中・漂う ON）'
        Instruction = 'Madoiro ホームを表示し、光の強さ「中」・光の動き「漂う」に設定して 3〜5 秒そのままにしてください。'
        PreWaitSec  = 3
    }
    3 = @{
        Name        = '③ アンビエント表示（水平線呼吸のみ）'
        Instruction = '設定またはクイックシートから「アンビエント表示を今すぐ試す」を起動し、時計・水平線のみの状態で待機してください。'
        PreWaitSec  = 3
    }
    4 = @{
        Name        = '④ ドロワー表示（全件スクロール/インデックス操作）'
        Instruction = 'ドロワーを開き、Enter 押下後の 10 秒間（CPU/gfxinfo計測中）に上下スクロール・文字インデックス操作を行ってください。その後 3 秒静止して meminfo を採取します。'
        PreWaitSec  = 2
    }
    5 = @{
        Name        = '⑤ 検索画面（待機 / 連続入力・波ローダー）'
        Instruction = '検索画面を開き、Enter 押下後の 10 秒間（計測中）に文字入力・削除を数回行い、終了後そのまま meminfo 採取まで待機してください。'
        PreWaitSec  = 2
    }
    6 = @{
        Name        = '⑥ 負荷往復後（ドロワー×10・検索×10・回転×5 → ホーム）'
        Instruction = 'ドロワー往復×10回・検索往復×10回・画面回転×5回（または縦横切替）を実施後、ホーム画面に戻って 3 秒待機してください。'
        PreWaitSec  = 3
    }
    7 = @{
        Name        = '⑦ バックグラウンド（他アプリ切替 30秒後）'
        Instruction = '他アプリ（例: 端末の「設定」画面）へ切り替えてください。Enter 押下後にスクリプトが 30 秒待機してから計測します。'
        PreWaitSec  = 30
    }
}

$script:AdbExe = Resolve-AdbExecutable -ExplicitPath $AdbPath
$script:TargetSerial = Resolve-TargetDevice -RequestedSerial $Serial
$clkTck = Get-ClkTck

$deviceModel = (Invoke-Adb -Arguments @('shell', 'getprop', 'ro.product.model') -AllowFailure).Text.Trim()
$androidVer = (Invoke-Adb -Arguments @('shell', 'getprop', 'ro.build.version.release') -AllowFailure).Text.Trim()
$sdkVer = (Invoke-Adb -Arguments @('shell', 'getprop', 'ro.build.version.sdk') -AllowFailure).Text.Trim()
$pkgDump = (Invoke-Adb -Arguments @('shell', 'dumpsys', 'package', $Package) -AllowFailure).Text
$verName = if ($pkgDump -match 'versionName=([^\s]+)') { $Matches[1] } else { 'unknown' }
$verCode = if ($pkgDump -match 'versionCode=(\d+)') { $Matches[1] } else { 'unknown' }

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host " Madoiro 実機パフォーマンス計測" -ForegroundColor Cyan
Write-Host " 端末    : $deviceModel (Android $androidVer / API $sdkVer / Serial: $script:TargetSerial)"
Write-Host " パッケージ: $Package (versionName=$verName, versionCode=$verCode, CLK_TCK=$clkTck)"
Write-Host " シナリオ: $($Scenarios -join ', ') | CPU/Gfx窓=${DurationSeconds}s | Memサンプル=${MemSamples}回中央値"
Write-Host "==========================================================" -ForegroundColor Cyan

$results = @()
$baselineIdlePss = $null
$baselineActivePss = $null
$baselineActiveGfx = $null

foreach ($id in $Scenarios) {
    if (-not $scenarioMeta.ContainsKey($id)) {
        Write-Warning "未知のシナリオ番号 $id をスキップします (有効値: 1..7)。"
        continue
    }
    $meta = $scenarioMeta[$id]
    Write-Host ""
    Write-Host ">>> $($meta.Name)" -ForegroundColor Yellow
    Write-Host "    $($meta.Instruction)"
    if (-not $NonInteractive) {
        Read-Host "    準備できたら Enter を押してください"
    }

    $appPid = Get-AppPid -Pkg $Package
    if (-not $appPid) {
        Write-Warning "$Package の PID が見つかりません。先に Madoiro を起動してから再試行してください。"
        continue
    }

    $waitSec = [int]$meta.PreWaitSec
    if ($waitSec -gt 3) {
        Write-Host "    バックグラウンド定着待機中 (${waitSec}秒)..." -ForegroundColor DarkGray
    }
    Start-Sleep -Seconds $waitSec

    Write-Host "    [1/2] CPU% / gfxinfo 計測中 (${DurationSeconds}秒)..." -ForegroundColor Green
    $win = Measure-CpuAndGfxWindow -Pkg $Package -PidStr $appPid -ClkTck $clkTck -WindowSec $DurationSeconds

    if ($id -eq 4 -or $id -eq 5) {
        Write-Host "    操作停止後 3秒安定待ち..." -ForegroundColor DarkGray
        Start-Sleep -Seconds 3
    }

    Write-Host "    [2/2] dumpsys meminfo (${MemSamples}回中央値) 採取中..." -ForegroundColor Green
    $mem = Measure-MemInfoMedian -Pkg $Package -Samples $MemSamples

    if ($id -eq 1 -and $null -ne $mem.TotalPssMb) {
        $baselineIdlePss = $mem.TotalPssMb
    }
    if ($id -eq 2) {
        if ($null -ne $mem.TotalPssMb) { $baselineActivePss = $mem.TotalPssMb }
        if ($null -ne $mem.GraphicsMb) { $baselineActiveGfx = $mem.GraphicsMb }
    }

    $overReasons = @()
    $hints = @()

    switch ($id) {
        1 {
            if ($null -ne $mem.TotalPssMb -and $mem.TotalPssMb -gt 90.0) { $overReasons += "Total PSS > 90MB" }
            if ($null -ne $mem.GraphicsMb -and $mem.GraphicsMb -gt 20.0) { $overReasons += "Graphics > 20MB" }
            if ($null -ne $win.CpuPct -and $win.CpuPct -gt 0.5) { $overReasons += "CPU > 0.5%" }
            if ($null -ne $win.Gfx.TotalFrames -and $win.Gfx.TotalFrames -gt 2) { $overReasons += "Frames > 2" }
        }
        2 {
            if ($null -ne $mem.TotalPssMb -and $mem.TotalPssMb -gt 105.0) { $overReasons += "Total PSS > 105MB" }
            if ($null -ne $mem.GraphicsMb -and $mem.GraphicsMb -gt 28.0) {
                $overReasons += "Graphics > 28MB"
                $hints += "HomeLightPhaseController を 30fps(33ms)/20fps(50ms) 量子化検討"
            }
            if ($null -ne $win.CpuPct -and $win.CpuPct -gt 4.0) {
                $overReasons += "CPU > 4.0%"
                $hints += "HomeLightPhaseController で quantizePhase による描画間引き実施推奨"
            }
            if ($null -ne $win.Gfx.P90Ms -and $win.Gfx.P90Ms -gt 8) { $overReasons += "90th > 8ms" }
            if ($null -ne $win.Gfx.P95Ms -and $win.Gfx.P95Ms -gt 12) { $overReasons += "95th > 12ms" }
            if ($null -ne $win.Gfx.JankyPct -and $win.Gfx.JankyPct -gt 2.0) { $overReasons += "Janky > 2%" }
        }
        3 {
            if ($null -ne $mem.TotalPssMb -and $mem.TotalPssMb -gt 95.0) { $overReasons += "Total PSS > 95MB" }
            if ($null -ne $mem.GraphicsMb -and $mem.GraphicsMb -gt 22.0) { $overReasons += "Graphics > 22MB" }
            if ($null -ne $win.CpuPct -and $win.CpuPct -gt 1.5) { $overReasons += "CPU > 1.5%" }
            if ($null -ne $win.Gfx.P95Ms -and $win.Gfx.P95Ms -gt 10) { $overReasons += "95th > 10ms" }
            if ($null -ne $win.Gfx.JankyPct -and $win.Gfx.JankyPct -gt 1.0) { $overReasons += "Janky > 1%" }
        }
        4 {
            if ($null -ne $mem.TotalPssMb -and $mem.TotalPssMb -gt 135.0) {
                $overReasons += "Total PSS > 135MB"
                $hints += "AppIconCache 上限を 8MB→6MB・アイコン解像度を 144px→128px へ引下げ推奨"
            }
            if ($null -ne $mem.GraphicsMb -and $mem.GraphicsMb -gt 35.0) { $overReasons += "Graphics > 35MB" }
            if ($null -ne $win.Gfx.P90Ms -and $win.Gfx.P90Ms -gt 12) { $overReasons += "90th > 12ms" }
            if ($null -ne $win.Gfx.P95Ms -and $win.Gfx.P95Ms -gt 16) { $overReasons += "95th > 16ms" }
            if ($null -ne $win.Gfx.JankyPct -and $win.Gfx.JankyPct -gt 5.0) { $overReasons += "Janky > 5%" }
        }
        5 {
            if ($null -ne $mem.TotalPssMb -and $mem.TotalPssMb -gt 125.0) { $overReasons += "Total PSS > 125MB" }
            if ($null -ne $mem.GraphicsMb -and $mem.GraphicsMb -gt 30.0) { $overReasons += "Graphics > 30MB" }
            if ($null -ne $win.Gfx.P95Ms -and $win.Gfx.P95Ms -gt 14) { $overReasons += "95th > 14ms" }
            if ($null -ne $win.Gfx.JankyPct -and $win.Gfx.JankyPct -gt 3.0) { $overReasons += "Janky > 3%" }
        }
        6 {
            $refPss = if ($null -ne $baselineActivePss) { $baselineActivePss } else { $baselineIdlePss }
            if ($null -ne $mem.TotalPssMb -and $null -ne $refPss -and ($mem.TotalPssMb - $refPss) -gt 15.0) {
                $overReasons += ("PSS増分 +{0:F2}MB > 15MB" -f ($mem.TotalPssMb - $refPss))
                $hints += "キャッシュ解放・リーク有無を確認"
            }
            if ($null -ne $mem.GraphicsMb -and $null -ne $baselineActiveGfx -and ($mem.GraphicsMb - $baselineActiveGfx) -gt 5.0) {
                $overReasons += ("Graphics増分 +{0:F2}MB > 5MB" -f ($mem.GraphicsMb - $baselineActiveGfx))
            }
            if ($null -ne $win.CpuPct -and $win.CpuPct -gt 4.0) { $overReasons += "CPU > 4.0%" }
            if ($null -ne $mem.AppContexts -and $mem.AppContexts -ne 1) {
                $overReasons += "AppContexts=$($mem.AppContexts) != 1"
                $hints += "Activity/Context リーク修正が必要"
            }
        }
        7 {
            if ($null -ne $mem.TotalPssMb -and $mem.TotalPssMb -gt 70.0) { $overReasons += "Total PSS > 70MB" }
            if ($null -ne $mem.GraphicsMb -and $mem.GraphicsMb -gt 10.0) { $overReasons += "Graphics > 10MB" }
            if ($null -ne $win.CpuPct -and $win.CpuPct -gt 0.2) { $overReasons += "CPU > 0.2%" }
            if ($null -ne $win.Gfx.TotalFrames -and $win.Gfx.TotalFrames -gt 0) { $overReasons += "Frames > 0" }
        }
    }

    $verdict = if ($overReasons.Count -eq 0) { 'PASS' } else { "OVER ($($overReasons -join '; '))" }

    $row = [pscustomobject]@{
        Id           = $id
        Name         = $meta.Name
        TotalPssMb   = $mem.TotalPssMb
        JavaHeapMb   = $mem.JavaHeapMb
        NativeHeapMb = $mem.NativeHeapMb
        GraphicsMb   = $mem.GraphicsMb
        Views        = $mem.Views
        AppContexts  = $mem.AppContexts
        CpuPct       = $win.CpuPct
        TotalFrames  = $win.Gfx.TotalFrames
        JankyPct     = $win.Gfx.JankyPct
        P50Ms        = $win.Gfx.P50Ms
        P90Ms        = $win.Gfx.P90Ms
        P95Ms        = $win.Gfx.P95Ms
        P99Ms        = $win.Gfx.P99Ms
        Verdict      = $verdict
        Hints        = ($hints -join ' / ')
    }
    $results += $row

    Write-Host ("    結果: PSS={0}MB | Java={1}MB | Native={2}MB | Graphics={3}MB | Views={4} | AppContexts={5} | CPU={6}% | Frames={7} | Janky={8}% | P90={9}ms P95={10}ms | {11}" -f `
        (Format-Val $row.TotalPssMb '' 'F2'),
        (Format-Val $row.JavaHeapMb '' 'F2'),
        (Format-Val $row.NativeHeapMb '' 'F2'),
        (Format-Val $row.GraphicsMb '' 'F2'),
        (Format-Val $row.Views),
        (Format-Val $row.AppContexts),
        (Format-Val $row.CpuPct '' 'F2'),
        (Format-Val $row.TotalFrames),
        (Format-Val $row.JankyPct '' 'F2'),
        (Format-Val $row.P90Ms),
        (Format-Val $row.P95Ms),
        $row.Verdict)
}

$mdLines = @()
$mdLines += "# Madoiro 実機パフォーマンス計測結果"
$mdLines += ""
$mdLines += "- 計測日時: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss zzz')"
$mdLines += "- 端末: $deviceModel (Android $androidVer / API $sdkVer / Serial: ``$script:TargetSerial``)"
$mdLines += "- パッケージ: ``$Package`` (``versionName=$verName``, ``versionCode=$verCode``)"
$mdLines += ""
$mdLines += "| シナリオ | Total PSS | Java / Native Heap | Graphics | Views / Contexts | CPU% (1コア) | Frames | Janky% | 50th / 90th / 95th / 99th (ms) | 判定 |"
$mdLines += "|---|---|---|---|---|---|---|---|---|---|"

foreach ($r in $results) {
    $heapStr = "$(Format-Val $r.JavaHeapMb 'MB' 'F1') / $(Format-Val $r.NativeHeapMb 'MB' 'F1')"
    $vcStr = "$(Format-Val $r.Views) / $(Format-Val $r.AppContexts)"
    $pctStr = "$(Format-Val $r.P50Ms) / $(Format-Val $r.P90Ms) / $(Format-Val $r.P95Ms) / $(Format-Val $r.P99Ms)"
    $mdLines += "| $($r.Name) | $(Format-Val $r.TotalPssMb ' MB' 'F2') | $heapStr | $(Format-Val $r.GraphicsMb ' MB' 'F2') | $vcStr | $(Format-Val $r.CpuPct '%' 'F2') | $(Format-Val $r.TotalFrames) | $(Format-Val $r.JankyPct '%' 'F2') | $pctStr | $($r.Verdict) |"
}

$hintsOut = @($results | Where-Object { $_.Hints })
if ($hintsOut.Count -gt 0) {
    $mdLines += ""
    $mdLines += "## 許容目安超過時の推奨アクション"
    foreach ($h in $hintsOut) {
        $mdLines += "- **$($h.Name)**: $($h.Hints)"
    }
}

$mdText = $mdLines -join "`r`n"
Write-Host ""
Write-Host "================ Markdown サマリ ================" -ForegroundColor Cyan
Write-Host $mdText

if ($OutputMarkdown) {
    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($OutputMarkdown, $mdText + "`r`n", $utf8NoBom)
    Write-Host "保存しました: $OutputMarkdown" -ForegroundColor Green
}

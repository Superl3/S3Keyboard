param(
    [Parameter(Mandatory = $true)]
    [string]$Serial,

    [string]$OutputPath = ""
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $repoRoot
. .\scripts\env.ps1

$adb = (Resolve-Path ".\.android-tools\android-sdk\platform-tools\adb.exe").Path
$packageName = "com.superl3.s3keyboard"
$tempPrefs = Join-Path $env:TEMP ("s3keyboard-safe-diagnostics-{0}.xml" -f [guid]::NewGuid().ToString("N"))

function Get-PrefString([xml]$Prefs, [string]$Name) {
    $node = @($Prefs.map.string) | Where-Object { $_.name -eq $Name } | Select-Object -First 1
    if ($null -eq $node) {
        return ""
    }
    return [string]$node.InnerText
}

function Get-PrefLong([xml]$Prefs, [string]$Name) {
    $node = @($Prefs.map.long) | Where-Object { $_.name -eq $Name } | Select-Object -First 1
    if ($null -eq $node) {
        return [long]0
    }
    return [long]$node.value
}

function Convert-JsonArray([string]$Json) {
    if ([string]::IsNullOrWhiteSpace($Json)) {
        return @()
    }
    return @($Json | ConvertFrom-Json)
}

function Convert-JsonObject([string]$Json) {
    if ([string]::IsNullOrWhiteSpace($Json)) {
        return $null
    }
    return ($Json | ConvertFrom-Json)
}

$state = (& $adb -s $Serial get-state 2>$null | Select-Object -First 1)
if ($state -ne "device") {
    throw "ADB target is not connected: $Serial"
}

$packageDump = (& $adb -s $Serial shell dumpsys package $packageName) -join "`n"
if ($packageDump -notmatch "versionCode=(\d+)") {
    throw "S3 Keyboard is not installed on ADB target: $Serial"
}
$versionCode = [int]$Matches[1]
$versionName = "unknown"
if ($packageDump -match "versionName=([^\r\n]+)") {
    $versionName = $Matches[1].Trim()
}

$cmd = '"' + $adb + '" -s ' + $Serial + ' exec-out run-as ' + $packageName + ' cat shared_prefs/keyboard_preferences.xml > "' + $tempPrefs + '"'
try {
    & cmd.exe /d /s /c $cmd | Out-Null
    if (-not (Test-Path $tempPrefs)) {
        throw "Preferences snapshot was not created."
    }
    [xml]$prefs = Get-Content -Raw -Encoding UTF8 $tempPrefs
} catch {
    throw "Unable to read local S3 Keyboard diagnostics without exposing preference payloads."
} finally {
    if (Test-Path $tempPrefs) {
        Remove-Item $tempPrefs -Force -ErrorAction SilentlyContinue
    }
}

$epoch = Get-PrefLong $prefs "input_learning_epoch"
$marker = Get-PrefLong $prefs "input_learning_epoch_marker"
$currentEpoch = ($epoch -gt 0 -and $marker -eq $epoch)

$pattern = @()
$journal = @()
$profile = $null
$biasRaw = ""
if ($currentEpoch) {
    $pattern = Convert-JsonArray (Get-PrefString $prefs "typing_pattern_log")
    $journal = Convert-JsonArray (Get-PrefString $prefs "typing_event_journal_v1")
    $profile = Convert-JsonObject (Get-PrefString $prefs "dingul_touch_profile_v1")
    $biasRaw = Get-PrefString $prefs "touch_bias_stats"
}

$patternByType = [ordered]@{}
foreach ($event in $pattern) {
    $type = "unknown"
    if ($event.PSObject.Properties.Name -contains "type") {
        $type = [string]$event.type
    }
    if (-not $patternByType.Contains($type)) {
        $patternByType[$type] = 0
    }
    $patternByType[$type]++
}

$biasParts = if ([string]::IsNullOrWhiteSpace($biasRaw)) { @() } else { @($biasRaw -split ",") }
$touchCorrectionSamples = if ($biasParts.Count -ge 3) { [int]$biasParts[2] } else { 0 }
$globalGestureThresholdAdjustmentDp = if ($biasParts.Count -ge 5) { [int]$biasParts[3] } else { 0 }
$acceptedGestureSamples = if ($biasParts.Count -ge 5) { [int]$biasParts[4] } else { 0 }
$textSamples = if ($biasParts.Count -eq 11) { [int]$biasParts[9] } else { 0 }
$correctionSamples = if ($biasParts.Count -eq 11) { [int]$biasParts[10] } else { 0 }
$correctionRatePercent = if ($textSamples -gt 0) {
    [math]::Round((100.0 * $correctionSamples / $textSamples), 1)
} else {
    0.0
}
$directionGestureAdjustmentsDp = [ordered]@{
    up = if ($biasParts.Count -ge 9) { [int]$biasParts[5] } else { 0 }
    down = if ($biasParts.Count -ge 9) { [int]$biasParts[6] } else { 0 }
    left = if ($biasParts.Count -ge 9) { [int]$biasParts[7] } else { 0 }
    right = if ($biasParts.Count -ge 9) { [int]$biasParts[8] } else { 0 }
}

$profileEntries = 0
if ($null -ne $profile -and
        $profile.PSObject.Properties.Name -contains "learningEpoch" -and
        [long]$profile.learningEpoch -eq $epoch -and
        $null -ne $profile.entries) {
    $profileEntries = @($profile.entries.PSObject.Properties).Count
}

$releaseDiagnostics = Convert-JsonObject (Get-PrefString $prefs "release_safe_diagnostics_v1")
$lastSafeSession = $null
$recentActionCategories = @()
if ($null -ne $releaseDiagnostics) {
    if ($null -ne $releaseDiagnostics.session) {
        $surface = ""
        if ($null -ne $releaseDiagnostics.session.policy) {
            $surface = [string]$releaseDiagnostics.session.policy.surface
        }
        $lastSafeSession = [ordered]@{
            packageCategory = [string]$releaseDiagnostics.session.packageCategory
            profileId = [string]$releaseDiagnostics.session.profileId
            surface = $surface
            keyboardMode = [string]$releaseDiagnostics.session.keyboardMode
            remoteMode = [bool]$releaseDiagnostics.session.remoteMode
            oneFingerMode = [bool]$releaseDiagnostics.session.oneFingerMode
        }
    }
    if ($null -ne $releaseDiagnostics.actions) {
        $recentActionCategories = @($releaseDiagnostics.actions | ForEach-Object { [string]$_ })
    }
}

$pidText = (& $adb -s $Serial shell pidof $packageName 2>$null | Select-Object -First 1)
$fatalOrAnrCount = 0
$exceptionOrErrorLineCount = 0
$skippedFrameLineCount = 0
$gcLineCount = 0
$learningThreadPresent = $false
if (-not [string]::IsNullOrWhiteSpace($pidText)) {
    $pidText = $pidText.Trim()
    $logLines = @(& $adb -s $Serial logcat -d --pid=$pidText -v brief 2>$null)
    $fatalOrAnrCount = @($logLines | Select-String -Pattern "FATAL EXCEPTION|AndroidRuntime.*FATAL|ANR in com\.superl3\.s3keyboard").Count
    $exceptionOrErrorLineCount = @($logLines | Select-String -Pattern "Exception|Error").Count
    $skippedFrameLineCount = @($logLines | Select-String -Pattern "Skipped [0-9]+ frames").Count
    $gcLineCount = @($logLines | Select-String -Pattern "GC freed|concurrent copying GC|young concurrent copying GC").Count
    $threadLines = @(& $adb -s $Serial shell ps -T -p $pidText 2>$null)
    $learningThreadPresent = @($threadLines | Select-String -SimpleMatch "S3TouchLearning").Count -gt 0
}

$result = [ordered]@{
    schema = "s3-safe-usage-diagnostics-v1"
    serial = $Serial
    package = [ordered]@{
        versionCode = $versionCode
        versionName = $versionName
    }
    learning = [ordered]@{
        epochCurrent = $currentEpoch
        patternEvents = @($pattern).Count
        patternEventCapacity = 240
        patternTypes = $patternByType
        journalEvents = @($journal).Count
        journalEventCapacity = 240
        dingulProfileEntries = $profileEntries
        textSamples = $textSamples
        correctionSamples = $correctionSamples
        correctionRatePercent = $correctionRatePercent
        touchCorrectionSamples = $touchCorrectionSamples
        acceptedGestureSamples = $acceptedGestureSamples
        globalGestureThresholdAdjustmentDp = $globalGestureThresholdAdjustmentDp
        directionGestureAdjustmentsDp = $directionGestureAdjustmentsDp
    }
    releaseSafeDiagnostics = [ordered]@{
        present = ($null -ne $releaseDiagnostics)
        lastSession = $lastSafeSession
        recentActionCategories = $recentActionCategories
    }
    runtime = [ordered]@{
        learningThreadPresent = $learningThreadPresent
        fatalOrAnrCount = $fatalOrAnrCount
        exceptionOrErrorLineCount = $exceptionOrErrorLineCount
        skippedFrameLineCount = $skippedFrameLineCount
        gcLineCount = $gcLineCount
    }
    privacy = "Aggregates only. Raw typed text, touch coordinates, key codepoints, and preference payloads are not emitted."
}

$json = $result | ConvertTo-Json -Depth 8
if (-not [string]::IsNullOrWhiteSpace($OutputPath)) {
    $resolvedOutput = if ([System.IO.Path]::IsPathRooted($OutputPath)) {
        $OutputPath
    } else {
        Join-Path $repoRoot $OutputPath
    }
    $outputDir = Split-Path -Parent $resolvedOutput
    if (-not [string]::IsNullOrWhiteSpace($outputDir)) {
        New-Item -ItemType Directory -Force -Path $outputDir | Out-Null
    }
    Set-Content -Encoding UTF8 -Path $resolvedOutput -Value $json
}
$json

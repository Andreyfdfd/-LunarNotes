$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot
Set-Location $Root
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot'
$env:ANDROID_HOME = Join-Path $Root '.tools\android-sdk'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:GRADLE_USER_HOME = Join-Path $Root '.gradle-local'
$Gradle = Join-Path $Root '.tools\gradle-8.9\bin\gradle.bat'
$Adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
function Invoke-Checked {
    param([string]$Exe,[string[]]$Arguments)
    & $Exe @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Exe failed: $LASTEXITCODE" }
}
function Stage($Percent,$Status) {
    Write-Progress -Activity 'Lunar Notes Rework' -Status $Status -PercentComplete $Percent
    Write-Host $Status
}
try {
    Stage 5 'Checking tools and repository'
    foreach ($p in @($env:JAVA_HOME,$Gradle,$Adb)) {
        if (!(Test-Path $p)) { throw "Missing: $p" }
    }
    $branch = git branch --show-current
    if ($branch -ne 'feature/android-foundation') { throw 'Unexpected branch' }
    Stage 10 'Checking clean worktree and creating rollback reference'
    $dirty = git status --porcelain --untracked-files=no
    if ($LASTEXITCODE -ne 0 -or $dirty) { throw 'Tracked worktree must be clean.' }
    $stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
    Invoke-Checked 'git' @('branch',"backup/rework-$stamp")
    Invoke-Checked 'git' @('pull','--ff-only','origin','feature/android-foundation')
    Stage 15 'Building and validating'
    Invoke-Checked $Gradle @(':core:domain:test',':app:assembleDebug',':app:assembleDebugAndroidTest',':app:lintDebug','--max-workers=4','--console=plain')
    Stage 65 'Checking connected Android device'
    $devices = @(& $Adb devices | Where-Object { $_ -match '^\S+\s+device$' })
    if ($devices.Count -ne 1) { throw 'Connect exactly one authorized Android device and rerun.' }
    $serial = ($devices[0] -split '\s+')[0]
    Stage 75 'Installing update without clearing application data'
    Invoke-Checked $Adb @('-s',$serial,'install','-r',(Join-Path $Root 'app\build\outputs\apk\debug\app-debug.apk'))
    Stage 85 'Running instrumentation tests'
    Invoke-Checked $Gradle @(':app:connectedDebugAndroidTest','--max-workers=4','--console=plain')
    Stage 92 'Reinstalling application after instrumentation cleanup'
    Invoke-Checked $Adb @('-s',$serial,'install','-r',(Join-Path $Root 'app\build\outputs\apk\debug\app-debug.apk'))
    Stage 95 'Launching Lunar Notes'
    Invoke-Checked $Adb @('-s',$serial,'shell','am','start','-n','lunar.notes/.MainActivity')
    Stage 100 'Validation completed'
} finally {
    Write-Progress -Activity 'Lunar Notes Rework' -Completed
}

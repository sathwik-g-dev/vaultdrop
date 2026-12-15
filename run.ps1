param(
    [switch]$LocalH2
)

$mvn = Get-Command mvn -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source
$extraArgs = @()

if (-not $mvn) {
    $fallback = "C:\Users\swast\Documents\Codex\2026-11-13\i-x20\PlacementNoticeAnalyzer\.tools\apache-maven-3.9.16\bin\mvn.cmd"
    $localRepo = "C:\Users\swast\Documents\Codex\2026-11-13\i-x20\PlacementNoticeAnalyzer\.tools\m2-repository"
    if (Test-Path $fallback) {
        $mvn = $fallback
        if (Test-Path $localRepo) {
            $extraArgs += "-Dmaven.repo.local=$localRepo"
        }
    }
}

if (-not $mvn) {
    Write-Error "Maven not found on PATH."
    exit 1
}

if ($LocalH2) {
    $extraArgs += "-Dspring-boot.run.profiles=local"
}

& $mvn @extraArgs spring-boot:run

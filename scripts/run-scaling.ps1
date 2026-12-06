param(
    [Parameter(Mandatory)] [string] $Revision,
    [Parameter(Mandatory)] [string] $OutputDirectory,
    [string] $Java = 'java'
)

$ErrorActionPreference = 'Stop'
if (Test-Path -LiteralPath $OutputDirectory) {
    throw 'Choose a new result directory.'
}
New-Item -ItemType Directory -Path $OutputDirectory | Out-Null
$summary = Join-Path $OutputDirectory 'scaling-runs.csv'
$profiles = @('SMALL', 'MEDIUM', 'LARGE', 'EXTREME')
foreach ($size in $profiles) {
    $runs = if ($size -eq 'SMALL') { @('warmup', '1', '2') } else { @('1', '2') }
    foreach ($run in $runs) {
        $path = Join-Path $OutputDirectory "$size-$run.csv"
        Write-Host "Starting $size $run"
        & $Java -cp target/classes chronosnexus.DatasetBenchmark $size 2026 64 $Revision $path
        $exitCode = $LASTEXITCODE
        if (!(Test-Path -LiteralPath $path)) { throw "Benchmark did not write $path" }
        $lines = @(Get-Content -LiteralPath $path)
        if ($lines.Count -ne 2) { throw "Benchmark did not write one outcome to $path" }
        if (!(Test-Path -LiteralPath $summary)) { Set-Content -LiteralPath $summary -Value ("run," + $lines[0]) -Encoding utf8 }
        Add-Content -LiteralPath $summary -Value ("$run," + $lines[1]) -Encoding utf8
        if ($exitCode -ne 0) { Write-Host "$size $run recorded unsuccessful outcome, exit $exitCode" }
    }
}

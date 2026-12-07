param(
    [Parameter(Mandatory)] [string] $Revision,
    [Parameter(Mandatory)] [string] $OutputDirectory,
    [string] $Java = 'java'
)

$ErrorActionPreference = 'Stop'
if (Test-Path -LiteralPath $OutputDirectory) { throw 'Choose a new result directory.' }
New-Item -ItemType Directory -Path $OutputDirectory | Out-Null
$summary = Join-Path $OutputDirectory 'scheduler-runs.csv'
foreach ($size in @('SMALL', 'MEDIUM')) {
    $runs = if ($size -eq 'SMALL') { @('warmup', '1', '2') } else { @('1', '2') }
    foreach ($run in $runs) {
        $modes = if ($run -eq '2') { @('cached', 'uncached') } else { @('uncached', 'cached') }
        foreach ($mode in $modes) {
            $path = Join-Path $OutputDirectory "$size-$run-$mode.csv"
            Write-Host "Starting $size $run $mode"
            & $Java -cp target/classes chronosnexus.DatasetBenchmark $size 2026 64 $Revision $path $mode
            $exitCode = $LASTEXITCODE
            if (!(Test-Path -LiteralPath $path)) { throw "Benchmark did not write $path" }
            $lines = @(Get-Content -LiteralPath $path)
            if ($lines.Count -ne 2) { throw "Benchmark did not write one outcome to $path" }
            if (!(Test-Path -LiteralPath $summary)) {
                Set-Content -LiteralPath $summary -Value ("run,mode," + $lines[0]) -Encoding utf8
            }
            Add-Content -LiteralPath $summary -Value ("$run,$mode," + $lines[1]) -Encoding utf8
            if ($exitCode -ne 0) { Write-Host "$size $run $mode recorded unsuccessful outcome, exit $exitCode" }
        }
    }
}
exit 0

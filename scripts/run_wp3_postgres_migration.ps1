param(
    [string]$DbHost = $(if ($env:DB_HOST) { $env:DB_HOST } else { "localhost" }),
    [int]$Port = $(if ($env:DB_PORT) { [int]$env:DB_PORT } else { 5432 }),
    [string]$Username = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "postgres" }),
    [string]$Database = $(if ($env:DB_NAME) { $env:DB_NAME } else { "toeic_web_db" }),
    [string]$Password = $(if ($env:DB_PASSWORD) { $env:DB_PASSWORD } elseif ($env:PGPASSWORD) { $env:PGPASSWORD } else { "" }),
    [string]$PostgresBinDir = "C:\Program Files\PostgreSQL\18\bin",
    [switch]$ApplyRemediation,
    [switch]$PreCheckOnly,
    [switch]$PostVerifyOnly,
    [switch]$SkipBackup,
    [switch]$NonInteractive
)

$ErrorActionPreference = "Stop"

if ($PreCheckOnly -and $PostVerifyOnly) {
    throw "Khong the truyen dong thoi -PreCheckOnly va -PostVerifyOnly."
}

$RootDir = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$SchemaSql = Join-Path $RootDir "database\schema\gotoeic.sql"
$DatasetSql = Join-Path $RootDir "database\seed\Data_TOEIC_Mau.sql"
$PreCheckSql = Join-Path $PSScriptRoot "wp3_precheck_postgres.sql"
$RemediationSql = Join-Path $PSScriptRoot "wp3_remediate_postgres.sql"
$PostVerifySql = Join-Path $PSScriptRoot "wp3_post_verify_postgres.sql"
$BackupDir = Join-Path $RootDir "backups"

foreach ($required in @($SchemaSql, $DatasetSql, $PreCheckSql, $RemediationSql, $PostVerifySql)) {
    if (-not (Test-Path $required)) {
        throw "Khong tim thay file SQL bat buoc: $required"
    }
}

$psql = if (Test-Path (Join-Path $PostgresBinDir "psql.exe")) {
    Join-Path $PostgresBinDir "psql.exe"
} else {
    $cmd = Get-Command psql -ErrorAction SilentlyContinue
    if (-not $cmd) { throw "Khong tim thay psql.exe trong '$PostgresBinDir' hoac PATH." }
    $cmd.Source
}

$pgDump = if (Test-Path (Join-Path $PostgresBinDir "pg_dump.exe")) {
    Join-Path $PostgresBinDir "pg_dump.exe"
} else {
    $cmd = Get-Command pg_dump -ErrorAction SilentlyContinue
    if (-not $cmd) { throw "Khong tim thay pg_dump.exe trong '$PostgresBinDir' hoac PATH." }
    $cmd.Source
}

$previousPgPassword = $env:PGPASSWORD
$previousPgClientEncoding = $env:PGCLIENTENCODING
$previousOutputEncoding = [Console]::OutputEncoding
try {
    $env:PGCLIENTENCODING = "UTF8"
    [Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
    if (-not [string]::IsNullOrEmpty($Password)) {
        $env:PGPASSWORD = $Password
    } elseif ([string]::IsNullOrEmpty($env:PGPASSWORD)) {
        # Kiem tra xem PostgreSQL co chap nhan ket noi qua .pgpass/trust khong truoc khi hoi mat khau
        $prevPref = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        & $psql -X -w -h $DbHost -p $Port -U $Username -d $Database -c "SELECT 1;" *> $null
        $probeExit = $LASTEXITCODE
        $ErrorActionPreference = $prevPref

        if ($probeExit -ne 0) {
            if (-not $NonInteractive -and -not [Console]::IsInputRedirected -and [Environment]::UserInteractive) {
                $securePwd = Read-Host "Nhap mat khau PostgreSQL cho user '$Username'@${DbHost}:$Port/$Database" -AsSecureString
                $bstr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePwd)
                try {
                    $env:PGPASSWORD = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)
                } finally {
                    [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
                }
            } else {
                throw "Chua cung cap mat khau PostgreSQL (hay dat DB_PASSWORD / PGPASSWORD hoac truyen -Password)."
            }
        }
    }

    function Invoke-Psql {
        param(
            [string]$SqlFile,
            [string]$SqlQuery,
            [switch]$TuplesOnly
        )

        $argsList = @("-X", "-v", "ON_ERROR_STOP=1", "-h", $DbHost, "-p", $Port, "-U", $Username, "-d", $Database)
        if ($TuplesOnly) {
            $argsList += @("-t", "-A")
        }
        if ($SqlFile) {
            $argsList += @("-f", $SqlFile)
        } elseif ($SqlQuery) {
            $argsList += @("-c", $SqlQuery)
        } else {
            throw "Invoke-Psql yeu cau -SqlFile hoac -SqlQuery."
        }

        $prevPref = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        $rawOutput = & $psql @argsList 2>&1
        $exitCode = $LASTEXITCODE
        $ErrorActionPreference = $prevPref

        $stdoutLines = New-Object System.Collections.Generic.List[string]
        $errorLines = New-Object System.Collections.Generic.List[string]

        foreach ($entry in $rawOutput) {
            $line = [string]$entry
            if ($line -match '^\s*(psql:|NOTICE:|HINT:|DETAIL:|CONTEXT:).*\bNOTICE:\s*(.+)$' -or $line -match '^NOTICE:\s*(.+)$') {
                Write-Host "  [PG NOTICE] $line" -ForegroundColor DarkYellow
            } elseif ($line -match '^(psql:.*:\s*)?(ERROR|FATAL|PANIC):' -or $line -match '^\s*ERROR:\s+') {
                $errorLines.Add($line)
                Write-Host "  [PG ERROR]  $line" -ForegroundColor Red
            } else {
                $stdoutLines.Add($line)
                if (-not $TuplesOnly) {
                    Write-Host "  $line"
                }
            }
        }

        if ($exitCode -ne 0 -or $errorLines.Count -gt 0) {
            $joinedErr = if ($errorLines.Count -gt 0) { $errorLines -join " | " } else { "psql exited with code $exitCode" }
            throw "Loi PostgreSQL (exit=$exitCode): $joinedErr"
        }

        return $stdoutLines
    }

    function Get-TableSnapshot {
        $snapshotSql = @"
SELECT tbl || '=' || cnt FROM (
    SELECT 'users' AS tbl, COUNT(*) AS cnt, 1 AS ord FROM users
    UNION ALL SELECT 'exams', COUNT(*), 2 FROM exams
    UNION ALL SELECT 'parts', COUNT(*), 3 FROM parts
    UNION ALL SELECT 'topics', COUNT(*), 4 FROM topics
    UNION ALL SELECT 'levels', COUNT(*), 5 FROM levels
    UNION ALL SELECT 'questions', COUNT(*), 6 FROM questions
    UNION ALL SELECT 'exams_questions', COUNT(*), 7 FROM exams_questions
    UNION ALL SELECT 'exam_results', COUNT(*), 8 FROM exam_results
    UNION ALL SELECT 'user_exam_details', COUNT(*), 9 FROM user_exam_details
    UNION ALL SELECT 'login_attempts', COUNT(*), 10 FROM login_attempts
) s ORDER BY ord;
"@
        $lines = Invoke-Psql -SqlQuery $snapshotSql -TuplesOnly
        $map = [ordered]@{}
        foreach ($l in $lines) {
            if ($l -match '^([^=]+)=(\d+)$') {
                $map[$matches[1]] = [int]$matches[2]
            }
        }
        return $map
    }

    function Invoke-PostVerify {
        Write-Host "[8/8] DATA INTEGRITY & FK VERIFICATION (READ-ONLY): Chay $PostVerifySql..." -ForegroundColor Cyan
        $lines = Invoke-Psql -SqlFile $PostVerifySql

        $checkCount = 0
        $failedChecks = New-Object System.Collections.Generic.List[string]

        foreach ($line in $lines) {
            if ($line -match '^\s*WP3_CHECK\s*\|\s*([^|]+?)\s*\|\s*(-?\d+)\s*\|\s*([^|]+?)\s*\|\s*(PASS|FAIL)\s*$') {
                $checkCount++
                $checkName = $matches[1].Trim()
                $actualVal = $matches[2].Trim()
                $expectedRule = $matches[3].Trim()
                $status = $matches[4].Trim()
                if ($status -ne "PASS") {
                    $failedChecks.Add("${checkName}=${actualVal} (expected ${expectedRule})")
                }
            } elseif ($line -match '^\s*WP3_INFO\s*\|\s*([^|]+?)\s*\|\s*(-?\d+)\s*\|') {
                $infoName = $matches[1].Trim()
                $infoVal = [int]$matches[2]
                if ($infoVal -gt 0) {
                    Write-Host "  [WARN] $infoName=$infoVal (co cau hoi tuy chon chua gan gia tri)." -ForegroundColor Yellow
                }
            }
        }

        if ($checkCount -lt 34) {
            throw "Khong doc du so luong WP3_CHECK tu $PostVerifySql (chi nhan duoc $checkCount/34)."
        }
        if ($failedChecks.Count -gt 0) {
            throw "KIEM TRA TOAN VEN THAT BAI: $($failedChecks -join '; ')"
        }

        Write-Host "`n[PASS] Tat ca $checkCount/$checkCount kiem tra PostgreSQL READ-ONLY (ten de co dau, Q3, so luong, FK, khong trung lap) deu DAT." -ForegroundColor Green
    }

    if ($PostVerifyOnly) {
        Write-Host "[READ-ONLY MODE] Chi chay buoc kiem tra cuoi (khong backup, khong cleanup, khong migration)..." -ForegroundColor Cyan
        Invoke-PostVerify
        return
    }

    Write-Host "[1/8] PRE-CHECK: Kiem tra dieu kien cleanup & hien trang PostgreSQL (READ-ONLY)..." -ForegroundColor Cyan
    [void](Invoke-Psql -SqlFile $PreCheckSql)

    if ($PreCheckOnly) {
        Write-Host "[DONE] Che do PreCheckOnly ket thuc an toan (khong thay doi du lieu)." -ForegroundColor Green
        return
    }

    if (-not $SkipBackup) {
        if (-not (Test-Path $BackupDir)) {
            New-Item -ItemType Directory -Path $BackupDir | Out-Null
        }
        $ts = Get-Date -Format "yyyyMMdd_HHmmss"
        $backupFile = Join-Path $BackupDir "toeic_web_db_before_wp3_$ts.sql"
        Write-Host "[2/8] BACKUP: Tao ban sao luu tai $backupFile..." -ForegroundColor Cyan
        $prevPref = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        $dumpOut = & $pgDump -h $DbHost -p $Port -U $Username -d $Database --no-owner --no-privileges -f $backupFile 2>&1
        $dumpExit = $LASTEXITCODE
        $ErrorActionPreference = $prevPref
        if ($dumpExit -ne 0) {
            throw "pg_dump that bai (exit=$dumpExit): $($dumpOut -join ' ')"
        }
        Write-Host "  [OK] Da tao backup kich thuoc $((Get-Item $backupFile).Length) bytes." -ForegroundColor Green
    } else {
        Write-Host "[2/8] BACKUP: Bo qua do co -SkipBackup." -ForegroundColor Yellow
    }

    if ($ApplyRemediation) {
        Write-Host "[3/8] CLEANUP TRANSACTION: Chay wp3_remediate_postgres.sql trong transaction..." -ForegroundColor Cyan
        [void](Invoke-Psql -SqlFile $RemediationSql)
    } else {
        Write-Host "[3/8] CLEANUP TRANSACTION: Bo qua (chay voi -ApplyRemediation de don trung/dien Q3)." -ForegroundColor Yellow
    }

    Write-Host "[4/8] MIGRATION RUN 1: Chay gotoeic.sql + Data_TOEIC_Mau.sql..." -ForegroundColor Cyan
    [void](Invoke-Psql -SqlFile $SchemaSql)
    [void](Invoke-Psql -SqlFile $DatasetSql)

    Write-Host "[5/8] SNAPSHOT RUN 1: Ghi nhan so luong ban ghi sau lan chay 1..." -ForegroundColor Cyan
    $snap1 = Get-TableSnapshot
    foreach ($k in $snap1.Keys) {
        Write-Host ("  {0,-20} : {1}" -f $k, $snap1[$k])
    }

    Write-Host "[6/8] MIGRATION RUN 2: Chay lai gotoeic.sql + Data_TOEIC_Mau.sql de kiem tra idempotency..." -ForegroundColor Cyan
    [void](Invoke-Psql -SqlFile $SchemaSql)
    [void](Invoke-Psql -SqlFile $DatasetSql)

    Write-Host "[7/8] IDEMPOTENCY DIFF: Doi chieu Run 1 vs Run 2..." -ForegroundColor Cyan
    $snap2 = Get-TableSnapshot
    $diffErrors = New-Object System.Collections.Generic.List[string]
    foreach ($k in $snap1.Keys) {
        $c1 = $snap1[$k]
        $c2 = $snap2[$k]
        $status = if ($c1 -eq $c2) { "OK" } else { "CHANGED!" }
        Write-Host ("  {0,-20} : Run1={1} | Run2={2} [{3}]" -f $k, $c1, $c2, $status)
        if ($c1 -ne $c2) {
            $diffErrors.Add("${k}: Run1=$c1 != Run2=$c2")
        }
    }
    if ($diffErrors.Count -gt 0) {
        throw "VI PHAM IDEMPOTENCY: Lan chay 2 lam thay doi so luong ban ghi: $($diffErrors -join ', ')"
    }

    Invoke-PostVerify
} finally {
    if ($null -eq $previousPgPassword) {
        Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
    } else {
        $env:PGPASSWORD = $previousPgPassword
    }
    if ($null -eq $previousPgClientEncoding) {
        Remove-Item Env:PGCLIENTENCODING -ErrorAction SilentlyContinue
    } else {
        $env:PGCLIENTENCODING = $previousPgClientEncoding
    }
    [Console]::OutputEncoding = $previousOutputEncoding
}

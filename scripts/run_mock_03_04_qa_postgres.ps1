<#
.SYNOPSIS
    Safe idempotent PostgreSQL 18 QA runner for GoToeic Mock Test 03 (LR & SW) and Mock Test 04 (LR & SW).
.DESCRIPTION
    - Strictly targets QA databases ONLY (defaults to 'toeic_web_qa'; refuses 'toeic_web_db').
    - Reads PGPASSWORD/DB_PASSWORD or prompts interactively via SecureString (zero hardcoded secrets).
    - Performs mandatory atomic pg_dump backup before writing.
    - Optionally bootstraps schema + Mock Test 01 + Split + Mock Test 02 if -BootstrapBase is supplied on an empty QA DB.
    - Executes MockTest03_LR.sql, MockTest03_SW.sql, and MockTest04_LR_SW.sql twice in single-transaction runs and verifies 16-table idempotency.
    - Preserves pre-existing users, exam_results, user_exam_details, login_attempts, and catalogs.
    - Runs 24 READ-ONLY assertions in mock_test_03_04_qa_verify.sql.
#>
[CmdletBinding()]
param(
    [string]$DbHost = $(if ($env:DB_HOST) { $env:DB_HOST } else { "127.0.0.1" }),
    [int]$DbPort = $(if ($env:DB_PORT) { [int]$env:DB_PORT } else { 5432 }),
    [string]$DbName = "toeic_web_qa",
    [string]$DbUser = $(if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "postgres" }),
    [switch]$BootstrapBase,
    [switch]$VerifyOnly
)

$ErrorActionPreference = "Stop"

$RootDir = Split-Path -Parent $PSScriptRoot
$SchemaSql = Join-Path $RootDir "database\schema\gotoeic.sql"
$Mt01BaseSql = Join-Path $RootDir "database\seed\MockTest01_Full4Skills.sql"
$SplitSql = Join-Path $RootDir "database\seed\MockTest01_Split_LR_SW.sql"
$Mt02Sql = Join-Path $RootDir "database\seed\MockTest02_LR_SW.sql"
$Mt03LrSql = Join-Path $RootDir "database\seed\MockTest03_LR.sql"
$Mt03SwSql = Join-Path $RootDir "database\seed\MockTest03_SW.sql"
$Mt04Sql = Join-Path $RootDir "database\seed\MockTest04_LR_SW.sql"
$VerifySql = Join-Path $RootDir "scripts\mock_test_03_04_qa_verify.sql"
$ExpectedAssertions = 24

function Resolve-BinaryPath {
    param([string]$BinaryName, [string]$SiblingOf = "")
    if ($SiblingOf) {
        $cand = Join-Path (Split-Path -Parent $SiblingOf) $BinaryName
        if (Test-Path -LiteralPath $cand) { return $cand }
    }
    $cmd = Get-Command $BinaryName -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $roots = @("C:\Program Files\PostgreSQL\18\bin", "C:\Program Files\PostgreSQL\17\bin", "C:\Program Files\PostgreSQL\16\bin")
    foreach ($r in $roots) {
        $p = Join-Path $r $BinaryName
        if (Test-Path -LiteralPath $p) { return $p }
    }
    throw "Khong tim thay $BinaryName. Hay cai PostgreSQL client tools hoac them vao PATH."
}

function Invoke-PsqlFile {
    param([string]$PsqlPath, [string]$SqlFile, [switch]$SingleTransaction, [switch]$TuplesOnly)
    $psqlArgs = @("-h", $DbHost, "-p", $DbPort.ToString(), "-U", $DbUser, "-d", $DbName, "-w", "-v", "ON_ERROR_STOP=1", "-f", $SqlFile)
    if ($SingleTransaction) { $psqlArgs = @("--single-transaction") + $psqlArgs }
    if ($TuplesOnly) { $psqlArgs = @("-t", "-A") + $psqlArgs } else { $psqlArgs = @("-q") + $psqlArgs }
    $prevPref = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $out = & $PsqlPath @psqlArgs 2>&1
    $exit = $LASTEXITCODE
    $ErrorActionPreference = $prevPref
    if ($exit -ne 0) {
        throw "psql that bai (exit=$exit) khi chay '$SqlFile':`n$($out -join "`n")"
    }
    return $out
}

function Invoke-TempSqlQuery {
    param([string]$PsqlPath, [string]$SqlText, [System.Collections.Generic.List[string]]$TempFiles)
    $tmp = Join-Path $env:TEMP ("gotoeic_mt0304_" + [guid]::NewGuid().ToString("N") + ".sql")
    $TempFiles.Add($tmp) | Out-Null
    [System.IO.File]::WriteAllText($tmp, $SqlText, [System.Text.UTF8Encoding]::new($false))
    return Invoke-PsqlFile -PsqlPath $PsqlPath -SqlFile $tmp -TuplesOnly
}

function Get-SixteenTableCounts {
    param([string]$PsqlPath, [System.Collections.Generic.List[string]]$TempFiles)
    $sql = @"
SELECT tbl || '=' || cnt FROM (
    SELECT 'users' AS tbl, COUNT(*) AS cnt, 1 AS ord FROM users
    UNION ALL SELECT 'exams', COUNT(*), 2 FROM exams
    UNION ALL SELECT 'exam_sections', COUNT(*), 3 FROM exam_sections
    UNION ALL SELECT 'parts', COUNT(*), 4 FROM parts
    UNION ALL SELECT 'topics', COUNT(*), 5 FROM topics
    UNION ALL SELECT 'levels', COUNT(*), 6 FROM levels
    UNION ALL SELECT 'media_assets', COUNT(*), 7 FROM media_assets
    UNION ALL SELECT 'stimuli', COUNT(*), 8 FROM stimuli
    UNION ALL SELECT 'questions', COUNT(*), 9 FROM questions
    UNION ALL SELECT 'exams_questions', COUNT(*), 10 FROM exams_questions
    UNION ALL SELECT 'exam_results', COUNT(*), 11 FROM exam_results
    UNION ALL SELECT 'user_exam_details', COUNT(*), 12 FROM user_exam_details
    UNION ALL SELECT 'login_attempts', COUNT(*), 13 FROM login_attempts
    UNION ALL SELECT 'speaking_submissions', COUNT(*), 14 FROM speaking_submissions
    UNION ALL SELECT 'writing_submissions', COUNT(*), 15 FROM writing_submissions
    UNION ALL SELECT 'exam_drafts', COUNT(*), 16 FROM exam_drafts
) s ORDER BY ord;
"@
    $lines = Invoke-TempSqlQuery -PsqlPath $PsqlPath -SqlText $sql -TempFiles $TempFiles
    $map = [ordered]@{}
    foreach ($l in $lines) {
        if ($l -match '^([^=]+)=(\d+)$') { $map[$matches[1]] = [int]$matches[2] }
    }
    if ($map.Count -ne 16) {
        throw "Khong doc du snapshot 16 bang ($($map.Count)/16)."
    }
    return $map
}

function Get-BaselineSigs {
    param([string]$PsqlPath, [System.Collections.Generic.List[string]]$TempFiles)
    $sql = @"
SELECT 'users_max_id=' || COALESCE((SELECT MAX(id)::text FROM users), '0')
UNION ALL
SELECT 'exams_max_id=' || COALESCE((SELECT MAX(id)::text FROM exams), '0')
UNION ALL
SELECT 'questions_max_id=' || COALESCE((SELECT MAX(id)::text FROM questions), '0')
UNION ALL
SELECT 'exam_results_sig=' || COALESCE((SELECT COUNT(*)::text || ':' || md5(COALESCE(string_agg(id::text || '|' || user_id::text || '|' || exam_id::text || '|' || score::text, ',' ORDER BY id), '')) FROM exam_results), '0:')
UNION ALL
SELECT 'user_exam_details_sig=' || COALESCE((SELECT COUNT(*)::text || ':' || md5(COALESCE(string_agg(id::text || '|' || user_exam_id::text || '|' || questions_id::text, ',' ORDER BY id), '')) FROM user_exam_details), '0:');
"@
    $lines = Invoke-TempSqlQuery -PsqlPath $PsqlPath -SqlText $sql -TempFiles $TempFiles
    $map = [ordered]@{}
    foreach ($l in $lines) {
        if ($l -match '^([^=]+)=(.*)$') { $map[$matches[1]] = $matches[2] }
    }
    return $map
}

function Convert-SecureStringToPlain {
    param([System.Security.SecureString]$Sec)
    $ptr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($Sec)
    try { return [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($ptr) }
    finally { if ($ptr -ne [IntPtr]::Zero) { [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) } }
}

$origPgPasswordExists = Test-Path Env:PGPASSWORD
$origPgPasswordValue = if ($origPgPasswordExists) { $env:PGPASSWORD } else { $null }
$origPgEncodingExists = Test-Path Env:PGCLIENTENCODING
$origPgEncodingValue = if ($origPgEncodingExists) { $env:PGCLIENTENCODING } else { $null }
$origOutputEncoding = [Console]::OutputEncoding
$tempFiles = New-Object System.Collections.Generic.List[string]

try {
    if ($DbName -ieq "toeic_web_db") {
        throw "TU CHOI THUC THI: Script QA chi duoc phep chay tren QA database (vi du 'toeic_web_qa'), khong ghi vao 'toeic_web_db'."
    }
    foreach ($f in @($SchemaSql, $Mt01BaseSql, $SplitSql, $Mt02Sql, $Mt03LrSql, $Mt03SwSql, $Mt04Sql, $VerifySql)) {
        if (-not (Test-Path -LiteralPath $f)) { throw "Thieu file SQL bat buoc: $f" }
    }

    $psql = Resolve-BinaryPath -BinaryName "psql.exe"
    $pgDump = if (-not $VerifyOnly) { Resolve-BinaryPath -BinaryName "pg_dump.exe" -SiblingOf $psql } else { $null }

    if ([string]::IsNullOrWhiteSpace($env:PGPASSWORD) -and -not [string]::IsNullOrWhiteSpace($env:DB_PASSWORD)) {
        $env:PGPASSWORD = $env:DB_PASSWORD
    }
    if ([string]::IsNullOrWhiteSpace($env:PGPASSWORD)) {
        $secPwd = Read-Host -AsSecureString "Nhap mat khau PostgreSQL cho '$DbUser' (database '$DbName')"
        $plainPwd = Convert-SecureStringToPlain $secPwd
        if ([string]::IsNullOrWhiteSpace($plainPwd)) {
            throw "Mat khau trong. Dung an toan."
        }
        $env:PGPASSWORD = $plainPwd
    }

    $env:PGCLIENTENCODING = "UTF8"
    [Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)

    [void](Invoke-TempSqlQuery -PsqlPath $psql -SqlText "SELECT 1;" -TempFiles $tempFiles)
    Write-Host "[PREFLIGHT] Ket noi PostgreSQL '$DbName' thanh cong." -ForegroundColor Cyan

    if (-not $VerifyOnly) {
        $backupDir = Join-Path $RootDir "backups"
        New-Item -ItemType Directory -Force -Path $backupDir | Out-Null
        $ts = Get-Date -Format "yyyyMMdd_HHmmss"
        $bak = Join-Path $backupDir "pre_mock0304_${DbName}_${ts}.sql"
        $bakTmp = "$bak.tmp"
        $tempFiles.Add($bakTmp) | Out-Null

        Write-Host "[1/5] BACKUP BAT BUOC: Sao luu '$DbName'..." -ForegroundColor Cyan
        $prevPref = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        $dumpOut = & $pgDump -h $DbHost -p $DbPort -U $DbUser -d $DbName -w --no-owner --no-privileges -f $bakTmp 2>&1
        $dumpExit = $LASTEXITCODE
        $ErrorActionPreference = $prevPref
        if ($dumpExit -ne 0 -or -not (Test-Path -LiteralPath $bakTmp) -or ((Get-Item -LiteralPath $bakTmp).Length -le 0)) {
            Remove-Item -LiteralPath $bakTmp -Force -ErrorAction SilentlyContinue
            throw "BACKUP THAT BAI (exit=$dumpExit): $($dumpOut -join ' ')"
        }
        Move-Item -LiteralPath $bakTmp -Destination $bak -Force
        Write-Host "  [OK] Backup hop le: $bak ($((Get-Item -LiteralPath $bak).Length) bytes)" -ForegroundColor Green

        if ($BootstrapBase) {
            Write-Host "[2/5] BOOTSTRAP SCHEMA + MOCK 01 SPLIT + MOCK 02 (vi co -BootstrapBase)..." -ForegroundColor Cyan
            [void](Invoke-PsqlFile -PsqlPath $psql -SqlFile $SchemaSql -SingleTransaction)
            [void](Invoke-PsqlFile -PsqlPath $psql -SqlFile $Mt01BaseSql -SingleTransaction)
            [void](Invoke-PsqlFile -PsqlPath $psql -SqlFile $SplitSql -SingleTransaction)
            [void](Invoke-PsqlFile -PsqlPath $psql -SqlFile $Mt02Sql -SingleTransaction)
        } else {
            $baseCount = Invoke-TempSqlQuery -PsqlPath $psql -SqlText "SELECT CASE WHEN to_regclass(current_schema() || '.exams') IS NULL THEN '0' ELSE (SELECT COUNT(*)::text FROM exams WHERE exam_code IN ('GOTOEIC_MOCK_TEST_01_LR', 'GOTOEIC_MOCK_TEST_01_SW', 'GOTOEIC_MOCK_TEST_02_LR', 'GOTOEIC_MOCK_TEST_02_SW')) END;" -TempFiles $tempFiles
            if (($baseCount | Select-Object -First 1) -ne '4') {
                throw "Database '$DbName' chua co du 4 de Mock 01 Split / Mock 02. Hay chay run_mock_expansion_qa_postgres.ps1 truoc hoac dung -BootstrapBase."
            }
            Write-Host "[2/5] Da xac nhan Mock 01 Split & Mock 02 ton tai trong '$DbName'." -ForegroundColor Green
        }

        $preBaseline = Get-BaselineSigs -PsqlPath $psql -TempFiles $tempFiles

        Write-Host "[3/5] CHAY LAN 1: Seed Mock Test 03 (LR & SW) + Mock Test 04 (LR & SW)..." -ForegroundColor Cyan
        [void](Invoke-PsqlFile -PsqlPath $psql -SqlFile $Mt03LrSql -SingleTransaction)
        [void](Invoke-PsqlFile -PsqlPath $psql -SqlFile $Mt03SwSql -SingleTransaction)
        [void](Invoke-PsqlFile -PsqlPath $psql -SqlFile $Mt04Sql -SingleTransaction)
        $snap1 = Get-SixteenTableCounts -PsqlPath $psql -TempFiles $tempFiles

        Write-Host "[4/5] CHAY LAN 2: Kiem tra Idempotency 16 bang..." -ForegroundColor Cyan
        [void](Invoke-PsqlFile -PsqlPath $psql -SqlFile $Mt03LrSql -SingleTransaction)
        [void](Invoke-PsqlFile -PsqlPath $psql -SqlFile $Mt03SwSql -SingleTransaction)
        [void](Invoke-PsqlFile -PsqlPath $psql -SqlFile $Mt04Sql -SingleTransaction)
        $snap2 = Get-SixteenTableCounts -PsqlPath $psql -TempFiles $tempFiles

        foreach ($k in $snap1.Keys) {
            if ($snap1[$k] -ne $snap2[$k]) {
                throw "IDEMPOTENCY FAILED tai bang '$k': Run1=$($snap1[$k]), Run2=$($snap2[$k])"
            }
        }
        Write-Host "  [OK] Run 1 == Run 2 tren tat ca 16 bang!" -ForegroundColor Green

        $postBaseline = Get-BaselineSigs -PsqlPath $psql -TempFiles $tempFiles
        if ($preBaseline['exam_results_sig'] -ne $postBaseline['exam_results_sig']) {
            throw "CANH BAO: Lich su thi (exam_results) da bi thay doi!"
        }
        if ($preBaseline['user_exam_details_sig'] -ne $postBaseline['user_exam_details_sig']) {
            throw "CANH BAO: Chi tiet bai thi (user_exam_details) da bi thay doi!"
        }
        Write-Host "  [OK] Bao toan 100% lich su thi & chi tiet bai lam." -ForegroundColor Green
    }

    Write-Host "[5/5] READ-ONLY VERIFICATION ($ExpectedAssertions assertions)..." -ForegroundColor Cyan
    $lines = Invoke-PsqlFile -PsqlPath $psql -SqlFile $VerifySql -TuplesOnly
    $pass = 0
    $fail = 0
    foreach ($l in $lines) {
        if ($l -match '^MT0304_CHECK\|([^|]+)\|([^|]+)\|([^|]+)\|(PASS|FAIL)$') {
            $name = $matches[1]; $act = $matches[2]; $exp = $matches[3]; $st = $matches[4]
            if ($st -eq 'PASS') {
                $pass++
                Write-Host ("  [PASS] {0,-32} actual={1} expected={2}" -f $name, $act, $exp) -ForegroundColor Green
            } else {
                $fail++
                Write-Host ("  [FAIL] {0,-32} actual={1} expected={2}" -f $name, $act, $exp) -ForegroundColor Red
            }
        }
    }
    if ($fail -gt 0 -or $pass -ne $ExpectedAssertions) {
        throw "QA VERIFY THAT BAI: Pass=$pass/$ExpectedAssertions, Fail=$fail"
    }
    Write-Host "[SUCCESS] Tat ca $pass/$ExpectedAssertions assertions PASS tren '$DbName'!" -ForegroundColor Green
} finally {
    foreach ($tf in $tempFiles) {
        if ($tf -and (Test-Path -LiteralPath $tf)) {
            Remove-Item -LiteralPath $tf -Force -ErrorAction SilentlyContinue
        }
    }
    if ($origPgPasswordExists) { $env:PGPASSWORD = $origPgPasswordValue } else { Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue }
    if ($origPgEncodingExists) { $env:PGCLIENTENCODING = $origPgEncodingValue } else { Remove-Item Env:PGCLIENTENCODING -ErrorAction SilentlyContinue }
    [Console]::OutputEncoding = $origOutputEncoding
}

<#
.SYNOPSIS
    Safe PostgreSQL 18 Deployment Runner for GoToeic - Mock Test 01 (Full 4 Skills).

.DESCRIPTION
    Enforces:
      1. Preflight checks (psql.exe, pg_dump.exe, host/port/db/user, mandatory password).
      2. Mandatory verified pg_dump backup to <root>\backups\ via temp file before any write.
      3. Pre-migration data preservation baseline snapshot (non-sensitive fields in $env:TEMP).
      4. Atomic execution (-1 --single-transaction + ON_ERROR_STOP=1) of gotoeic.sql and MockTest01_Full4Skills.sql.
      5. Double-run idempotency check across all 16 tables + preservation verification of pre-existing records.
      6. Exact count verification of all 26 READ-ONLY assertions in mock_test_01_verify_postgres.sql.
      7. Safe env var cleanup in try/finally (restores PGPASSWORD and PGCLIENTENCODING on exit or failure).

.NOTES
    SAFE ROLLBACK PROCEDURE (NEVER run DROP DATABASE blindly on live toeic_web_db without verifying backup!):
      Step 1: Verify backup exists, is readable, and size > 0 bytes:
              Get-Item .\backups\pre_mock01_<timestamp>.sql | Select-Object FullName, Length
      Step 2: Test restore into a separate temporary database first:
              psql -h localhost -p 5432 -U postgres -d postgres -v ON_ERROR_STOP=1 -c "CREATE DATABASE toeic_web_db_restore_test ENCODING 'UTF8';"
              psql -h localhost -p 5432 -U postgres -d toeic_web_db_restore_test -v ON_ERROR_STOP=1 -f .\backups\pre_mock01_<timestamp>.sql
      Step 3: Inspect restored data inside toeic_web_db_restore_test before deciding to swap/cut over manually.
#>
param(
    [string]$DbHost = "localhost",
    [int]$DbPort = 5432,
    [string]$DbName = "toeic_web_db",
    [string]$DbUser = "postgres",
    [switch]$VerifyOnly
)

$ErrorActionPreference = "Stop"
$ExpectedAssertionCount = 26

$RootDir = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$SchemaSql = Join-Path $RootDir "database\schema\gotoeic.sql"
$SeedSql = Join-Path $RootDir "database\seed\MockTest01_Full4Skills.sql"
$VerifySql = Join-Path $PSScriptRoot "mock_test_01_verify_postgres.sql"

function Resolve-BinaryPath {
    param([string]$BinaryName, [string]$SiblingOf = "")
    if ($SiblingOf) {
        $candidate = Join-Path (Split-Path $SiblingOf -Parent) $BinaryName
        if (Test-Path -LiteralPath $candidate) { return $candidate }
    }
    $cmd = Get-Command $BinaryName -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    $fallback = Join-Path "C:\Program Files\PostgreSQL\18\bin" $BinaryName
    if (Test-Path -LiteralPath $fallback) { return $fallback }
    throw "Khong tim thay cong cu bat buoc: $BinaryName (PostgreSQL 18)."
}

function Invoke-PsqlFile {
    param(
        [string]$PsqlPath,
        [string]$SqlFile,
        [switch]$TuplesOnly,
        [switch]$SingleTransaction
    )
    $argsList = @("-h", $DbHost, "-p", [string]$DbPort, "-U", $DbUser, "-d", $DbName, "-w", "-v", "ON_ERROR_STOP=1")
    if ($SingleTransaction) { $argsList += "--single-transaction" }
    if ($TuplesOnly) { $argsList += "-t"; $argsList += "-A" }
    $argsList += @("-f", $SqlFile)

    $prevPref = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $raw = & $PsqlPath @argsList 2>&1
    $exitCode = $LASTEXITCODE
    $ErrorActionPreference = $prevPref

    $out = New-Object System.Collections.Generic.List[string]
    $errs = New-Object System.Collections.Generic.List[string]
    foreach ($entry in $raw) {
        $line = [string]$entry
        if ($line -match '^NOTICE:' -or $line -match '^\s*psql:.*NOTICE:') {
            Write-Host "  [PG NOTICE] $line" -ForegroundColor DarkYellow
        } elseif ($line -match '^(psql:.*:\s*)?(ERROR|FATAL|PANIC):' -or $line -match '^\s*ERROR:\s+') {
            $errs.Add($line)
            Write-Host "  [PG ERROR]  $line" -ForegroundColor Red
        } else {
            $out.Add($line)
            if (-not $TuplesOnly) { Write-Host "  $line" }
        }
    }
    if ($exitCode -ne 0 -or $errs.Count -gt 0) {
        throw "psql that bai (exit=$exitCode): $($errs -join ' | ')"
    }
    return $out
}

function Invoke-TempSqlQuery {
    param([string]$PsqlPath, [string]$SqlText, [System.Collections.Generic.List[string]]$TempFiles)
    $tmpSql = Join-Path $env:TEMP ("gotoeic_m01_" + [guid]::NewGuid().ToString("N") + ".sql")
    $TempFiles.Add($tmpSql) | Out-Null
    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($tmpSql, $SqlText, $utf8NoBom)
    return Invoke-PsqlFile -PsqlPath $PsqlPath -SqlFile $tmpSql -TuplesOnly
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
        throw "Khong doc du snapshot 16 bang (nhan duoc $($map.Count)/16)."
    }
    return $map
}

function Get-ExistingDataBaseline {
    param([string]$PsqlPath, [System.Collections.Generic.List[string]]$TempFiles)
    # Non-sensitive primary-key & field checksums only (NO password / reset_token exported).
    $sql = @"
SELECT 'users_max_id=' || CASE WHEN to_regclass(current_schema() || '.users') IS NULL THEN '0'
    ELSE COALESCE((SELECT MAX(id)::text FROM users), '0') END
UNION ALL
SELECT 'exams_max_id=' || CASE WHEN to_regclass(current_schema() || '.exams') IS NULL THEN '0'
    ELSE COALESCE((SELECT MAX(id)::text FROM exams), '0') END
UNION ALL
SELECT 'parts_ids=' || CASE WHEN to_regclass(current_schema() || '.parts') IS NULL THEN 'NONE'
    ELSE COALESCE((SELECT string_agg(id::text || ':' || code, ',' ORDER BY id) FROM parts), '') END
UNION ALL
SELECT 'topics_ids=' || CASE WHEN to_regclass(current_schema() || '.topics') IS NULL THEN 'NONE'
    ELSE COALESCE((SELECT string_agg(id::text || ':' || name, ',' ORDER BY id) FROM topics), '') END
UNION ALL
SELECT 'levels_ids=' || CASE WHEN to_regclass(current_schema() || '.levels') IS NULL THEN 'NONE'
    ELSE COALESCE((SELECT string_agg(id::text || ':' || name, ',' ORDER BY id) FROM levels), '') END
UNION ALL
SELECT 'questions_max_id=' || CASE WHEN to_regclass(current_schema() || '.questions') IS NULL THEN '0'
    ELSE COALESCE((SELECT MAX(id)::text FROM questions), '0') END
UNION ALL
SELECT 'exam_results_sig=' || CASE WHEN to_regclass(current_schema() || '.exam_results') IS NULL THEN 'NONE'
    ELSE COALESCE((SELECT COUNT(*)::text || ':' || md5(COALESCE(string_agg(id::text || '|' || user_id::text || '|' || exam_id::text || '|' || score::text || '|' || total_correct::text || '|' || total_questions::text, ',' ORDER BY id), '')) FROM exam_results), '0:') END
UNION ALL
SELECT 'user_exam_details_sig=' || CASE WHEN to_regclass(current_schema() || '.user_exam_details') IS NULL THEN 'NONE'
    ELSE COALESCE((SELECT COUNT(*)::text || ':' || md5(COALESCE(string_agg(id::text || '|' || user_exam_id::text || '|' || questions_id::text || '|' || COALESCE(selected_option,'') || '|' || COALESCE(is_correct::text,'NULL'), ',' ORDER BY id), '')) FROM user_exam_details), '0:') END
UNION ALL
SELECT 'login_attempts_sig=' || CASE WHEN to_regclass(current_schema() || '.login_attempts') IS NULL THEN 'NONE'
    ELSE COALESCE((SELECT COUNT(*)::text || ':' || md5(COALESCE(string_agg(email || '|' || failed_attempts::text || '|' || COALESCE(locked_until::text,''), ',' ORDER BY email), '')) FROM login_attempts), '0:') END;
"@
    $lines = Invoke-TempSqlQuery -PsqlPath $PsqlPath -SqlText $sql -TempFiles $TempFiles
    $map = [ordered]@{}
    foreach ($l in $lines) {
        if ($l -match '^([^=]+)=(.*)$') { $map[$matches[1]] = $matches[2] }
    }
    return $map
}

function Get-TableSigUpToId {
    param([string]$PsqlPath, [string]$TableName, [int]$MaxId, [System.Collections.Generic.List[string]]$TempFiles)
    if ($MaxId -le 0) { return "0:" }
    $sql = switch ($TableName) {
        "users" { "SELECT COUNT(*)::text || ':' || md5(COALESCE(string_agg(id::text || '|' || email || '|' || COALESCE(role,'') || '|' || COALESCE(is_active::text,''), ',' ORDER BY id), '')) FROM users WHERE id <= $MaxId;" }
        "exams" { "SELECT COUNT(*)::text || ':' || md5(COALESCE(string_agg(id::text || '|' || title || '|' || duration_minutes::text, ',' ORDER BY id), '')) FROM exams WHERE id <= $MaxId;" }
        "questions" { "SELECT COUNT(*)::text || ':' || md5(COALESCE(string_agg(id::text || '|' || content || '|' || COALESCE(correct_answer,'NULL') || '|' || COALESCE(explanation,''), ',' ORDER BY id), '')) FROM questions WHERE id <= $MaxId;" }
        default { throw "Unsupported table '$TableName' in Get-TableSigUpToId" }
    }
    $lines = Invoke-TempSqlQuery -PsqlPath $PsqlPath -SqlText $sql -TempFiles $TempFiles
    return ($lines | Select-Object -First 1)
}

# Save initial environment state for guaranteed restoration in finally
$origPgPasswordExists = Test-Path Env:PGPASSWORD
$origPgPasswordValue = if ($origPgPasswordExists) { $env:PGPASSWORD } else { $null }
$origPgEncodingExists = Test-Path Env:PGCLIENTENCODING
$origPgEncodingValue = if ($origPgEncodingExists) { $env:PGCLIENTENCODING } else { $null }
$origOutputEncoding = [Console]::OutputEncoding
$tempFiles = New-Object System.Collections.Generic.List[string]

try {
    # ==================== PREFLIGHT CHECKS ====================
    if ([string]::IsNullOrWhiteSpace($DbHost)) { throw "Tham so -DbHost khong duoc de trong." }
    if ($DbPort -lt 1 -or $DbPort -gt 65535) { throw "Tham so -DbPort khong hop le ($DbPort)." }
    if ([string]::IsNullOrWhiteSpace($DbName)) { throw "Tham so -DbName khong duoc de trong." }
    if ([string]::IsNullOrWhiteSpace($DbUser)) { throw "Tham so -DbUser khong duoc de trong." }

    foreach ($reqFile in @($SchemaSql, $SeedSql, $VerifySql)) {
        if (-not (Test-Path -LiteralPath $reqFile)) {
            throw "Khong tim thay file SQL bat buoc: $reqFile"
        }
    }

    $psql = Resolve-BinaryPath -BinaryName "psql.exe"
    $pgDump = $null
    if (-not $VerifyOnly) {
        # Bat buoc co pg_dump.exe khi thuc hien thao tac ghi; tuyet doi khong bo qua backup.
        $pgDump = Resolve-BinaryPath -BinaryName "pg_dump.exe" -SiblingOf $psql
    }

    if ([string]::IsNullOrWhiteSpace($env:PGPASSWORD) -and -not [string]::IsNullOrWhiteSpace($env:DB_PASSWORD)) {
        $env:PGPASSWORD = $env:DB_PASSWORD
    }
    if ([string]::IsNullOrWhiteSpace($env:PGPASSWORD)) {
        throw "Thieu bien moi truong PGPASSWORD hoac DB_PASSWORD. Dung lai an toan truoc khi ket noi PostgreSQL."
    }

    $env:PGCLIENTENCODING = "UTF8"
    [Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)

    # Verify DB connectivity read-only before doing anything
    [void](Invoke-TempSqlQuery -PsqlPath $psql -SqlText "SELECT 1;" -TempFiles $tempFiles)

    if (-not $VerifyOnly) {
        # Capture pre-migration baseline of existing tables in $env:TEMP (no secrets stored)
        Write-Host "[0/4] PRE-SNAPSHOT: Ghi nhan trang thai du lieu hien co (tam thoi trong TEMP)..." -ForegroundColor Cyan
        $preBaseline = Get-ExistingDataBaseline -PsqlPath $psql -TempFiles $tempFiles
        $preUsersMaxId = [int]($preBaseline['users_max_id'])
        $preExamsMaxId = [int]($preBaseline['exams_max_id'])
        $preQMaxId = [int]($preBaseline['questions_max_id'])
        $preLegacyUsersSig = Get-TableSigUpToId -PsqlPath $psql -TableName "users" -MaxId $preUsersMaxId -TempFiles $tempFiles
        $preLegacyExamsSig = Get-TableSigUpToId -PsqlPath $psql -TableName "exams" -MaxId $preExamsMaxId -TempFiles $tempFiles
        $preLegacyQSig = Get-TableSigUpToId -PsqlPath $psql -TableName "questions" -MaxId $preQMaxId -TempFiles $tempFiles
        $baselineFile = Join-Path $env:TEMP ("gotoeic_m01_baseline_" + [guid]::NewGuid().ToString("N") + ".json")
        $tempFiles.Add($baselineFile) | Out-Null
        (@{ baseline = $preBaseline; legacyUsersSig = $preLegacyUsersSig; legacyExamsSig = $preLegacyExamsSig; legacyQSig = $preLegacyQSig } | ConvertTo-Json -Depth 4) | Set-Content -Encoding UTF8 $baselineFile

        # ==================== [1/4] MANDATORY ATOMIC BACKUP ====================
        $backupDir = Join-Path $RootDir "backups"
        New-Item -ItemType Directory -Force -Path $backupDir | Out-Null
        $ts = Get-Date -Format "yyyyMMdd_HHmmss"
        $bak = Join-Path $backupDir "pre_mock01_${ts}.sql"
        $bakTmp = "$bak.tmp"
        $tempFiles.Add($bakTmp) | Out-Null

        Write-Host "[1/4] BACKUP BAT BUOC: Sao luu database '$DbName'..." -ForegroundColor Cyan
        $prevPref = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        $dumpOut = & $pgDump -h $DbHost -p $DbPort -U $DbUser -d $DbName -w --no-owner --no-privileges -f $bakTmp 2>&1
        $dumpExit = $LASTEXITCODE
        $ErrorActionPreference = $prevPref

        if ($dumpExit -ne 0 -or -not (Test-Path -LiteralPath $bakTmp) -or ((Get-Item -LiteralPath $bakTmp).Length -le 0)) {
            Remove-Item -LiteralPath $bakTmp -Force -ErrorAction SilentlyContinue
            throw "BACKUP THAT BAI (exit=$dumpExit): Dung migration ngay lap tuc. Chi tiet: $($dumpOut -join ' ')"
        }
        Move-Item -LiteralPath $bakTmp -Destination $bak -Force
        if (-not (Test-Path -LiteralPath $bak) -or ((Get-Item -LiteralPath $bak).Length -le 0)) {
            throw "Xac minh file backup cuoi that bai ($bak). Dung migration ngay lap tuc."
        }
        $bakBytes = (Get-Item -LiteralPath $bak).Length
        Write-Host "  [OK] Backup hop le da tao tai: $bak ($bakBytes bytes)" -ForegroundColor Green

        # ==================== [2/4] TRANSACTIONAL DDL MIGRATION ====================
        Write-Host "[2/4] MIGRATION DDL (Single Transaction): $SchemaSql..." -ForegroundColor Cyan
        [void](Invoke-PsqlFile -PsqlPath $psql -SqlFile $SchemaSql -SingleTransaction)

        # ==================== [3/4] SEED RUN 1 (SINGLE TRANSACTION) ====================
        Write-Host "[3/4] SEED MOCK TEST 01 - LAN 1 (Single Transaction)..." -ForegroundColor Cyan
        [void](Invoke-PsqlFile -PsqlPath $psql -SqlFile $SeedSql -SingleTransaction)
        $snap1 = Get-SixteenTableCounts -PsqlPath $psql -TempFiles $tempFiles

        # ==================== [4/4] SEED RUN 2 (IDEMPOTENCY CHECK) ====================
        Write-Host "[4/4] SEED MOCK TEST 01 - LAN 2 (Kiem tra Idempotency 16 bang)..." -ForegroundColor Cyan
        [void](Invoke-PsqlFile -PsqlPath $psql -SqlFile $SeedSql -SingleTransaction)
        $snap2 = Get-SixteenTableCounts -PsqlPath $psql -TempFiles $tempFiles

        foreach ($k in $snap1.Keys) {
            if ($snap1[$k] -ne $snap2[$k]) {
                throw "IDEMPOTENCY FAILED tai bang '$k': Run1=$($snap1[$k]), Run2=$($snap2[$k])"
            }
        }
        Write-Host "  [OK] Run 1 == Run 2 tren tat ca 16 bang!" -ForegroundColor Green

        # Verify pre-existing user / exam / question / history integrity preserved
        $postBaseline = Get-ExistingDataBaseline -PsqlPath $psql -TempFiles $tempFiles
        $postLegacyUsersSig = Get-TableSigUpToId -PsqlPath $psql -TableName "users" -MaxId $preUsersMaxId -TempFiles $tempFiles
        $postLegacyExamsSig = Get-TableSigUpToId -PsqlPath $psql -TableName "exams" -MaxId $preExamsMaxId -TempFiles $tempFiles
        $postLegacyQSig = Get-TableSigUpToId -PsqlPath $psql -TableName "questions" -MaxId $preQMaxId -TempFiles $tempFiles

        if ($preUsersMaxId -gt 0 -and $preLegacyUsersSig -ne $postLegacyUsersSig) {
            throw "CANH BAO BAO TOAN: Du lieu tai khoan cu (users id <= $preUsersMaxId) da bi thay doi!"
        }
        if ($preExamsMaxId -gt 0 -and $preLegacyExamsSig -ne $postLegacyExamsSig) {
            throw "CANH BAO BAO TOAN: Cac de thi cu (exams id <= $preExamsMaxId) da bi thay doi!"
        }
        if ($preQMaxId -gt 0 -and $preLegacyQSig -ne $postLegacyQSig) {
            throw "CANH BAO BAO TOAN: Noi dung/dap an/giai thich cac cau hoi cu (id <= $preQMaxId) da bi thay doi!"
        }
        if ($preBaseline['exam_results_sig'] -ne 'NONE' -and $preBaseline['exam_results_sig'] -ne $postBaseline['exam_results_sig']) {
            throw "CANH BAO BAO TOAN: Bang exam_results (lich su thi) da bi thay doi!"
        }
        if ($preBaseline['user_exam_details_sig'] -ne 'NONE' -and $preBaseline['user_exam_details_sig'] -ne $postBaseline['user_exam_details_sig']) {
            throw "CANH BAO BAO TOAN: Bang user_exam_details (chi tiet bai lam) da bi thay doi!"
        }
        if ($preBaseline['login_attempts_sig'] -ne 'NONE' -and $preBaseline['login_attempts_sig'] -ne $postBaseline['login_attempts_sig']) {
            throw "CANH BAO BAO TOAN: Bang login_attempts da bi thay doi!"
        }
        foreach ($catPair in @(
            @{ name = 'parts'; pre = $preBaseline['parts_ids']; post = $postBaseline['parts_ids'] },
            @{ name = 'topics'; pre = $preBaseline['topics_ids']; post = $postBaseline['topics_ids'] },
            @{ name = 'levels'; pre = $preBaseline['levels_ids']; post = $postBaseline['levels_ids'] }
        )) {
            if ($catPair.pre -and $catPair.pre -ne 'NONE') {
                $postSet = $catPair.post -split ','
                foreach ($entry in ($catPair.pre -split ',')) {
                    if ($entry -and ($postSet -notcontains $entry)) {
                        throw "CANH BAO BAO TOAN: Ban ghi danh muc '$($catPair.name)' ($entry) bi mat!"
                    }
                }
            }
        }
        Write-Host "  [OK] Xac minh bao toan 100% du lieu cu (users, exams cu, questions cu, exam_results, user_exam_details, login_attempts, parts/topics/levels)!" -ForegroundColor Green
    }

    # ==================== [VERIFY] STRICT 26/26 READ-ONLY ASSERTIONS ====================
    Write-Host "[VERIFY] Chay kiem tra READ-ONLY ($ExpectedAssertionCount assertions): $VerifySql" -ForegroundColor Cyan
    $checkLines = Invoke-PsqlFile -PsqlPath $psql -SqlFile $VerifySql -TuplesOnly
    $passCount = 0
    $failCount = 0
    foreach ($line in $checkLines) {
        if ($line -match '^MOCK01_CHECK\|([^|]+)\|([^|]+)\|([^|]+)\|(PASS|FAIL)$') {
            $name = $matches[1]; $act = $matches[2]; $exp = $matches[3]; $st = $matches[4]
            if ($st -eq 'PASS') {
                $passCount++
                Write-Host ("  [PASS] {0,-34} actual={1} expected={2}" -f $name, $act, $exp) -ForegroundColor Green
            } else {
                $failCount++
                Write-Host ("  [FAIL] {0,-34} actual={1} expected={2}" -f $name, $act, $exp) -ForegroundColor Red
            }
        }
    }

    $totalChecked = $passCount + $failCount
    Write-Host "Ket qua xac minh: $passCount PASS, $failCount FAIL (tong $totalChecked / ky vong $ExpectedAssertionCount)" -ForegroundColor Cyan
    if ($failCount -gt 0 -or $totalChecked -ne $ExpectedAssertionCount -or $passCount -ne $ExpectedAssertionCount) {
        throw "KIEM TRA THAT BAI: Fail=$failCount, Pass=$passCount/$ExpectedAssertionCount, Total=$totalChecked/$ExpectedAssertionCount."
    }
    Write-Host "[SUCCESS] Tat ca $passCount/$ExpectedAssertionCount assertions PASS!" -ForegroundColor Green
} finally {
    # Clean up temporary SQL / baseline files
    foreach ($tf in $tempFiles) {
        if ($tf -and (Test-Path -LiteralPath $tf)) {
            Remove-Item -LiteralPath $tf -Force -ErrorAction SilentlyContinue
        }
    }
    # Restore exact initial environment variables
    if ($origPgPasswordExists) {
        $env:PGPASSWORD = $origPgPasswordValue
    } else {
        Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
    }
    if ($origPgEncodingExists) {
        $env:PGCLIENTENCODING = $origPgEncodingValue
    } else {
        Remove-Item Env:PGCLIENTENCODING -ErrorAction SilentlyContinue
    }
    [Console]::OutputEncoding = $origOutputEncoding
}

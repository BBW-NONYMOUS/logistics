param(
    [string]$MySqlExe = 'C:\xampp\mysql\bin\mysql.exe',
    [string]$DatabaseName = 'logistics_db',
    [string]$DbUser = 'root'
)

$ErrorActionPreference = 'Stop'
if (!(Test-Path -LiteralPath $MySqlExe)) {
    throw "MySQL client not found at $MySqlExe. Pass -MySqlExe with its path."
}
if ($DatabaseName -notmatch '^[A-Za-z0-9_]+$' -or $DbUser -notmatch '^[A-Za-z0-9_]+$') {
    throw 'Database name and user must contain only letters, numbers, or underscores.'
}

$previousPassword = $env:MYSQL_PWD
if ($env:LOGISTICS_DB_PASSWORD) {
    $env:MYSQL_PWD = $env:LOGISTICS_DB_PASSWORD
}
try {
    $locationId = & $MySqlExe "--user=$DbUser" --batch --skip-column-names $DatabaseName `
        --execute="SELECT id FROM locations WHERE name = 'Access Campus' AND is_external = 0 LIMIT 1"
    if ($LASTEXITCODE -ne 0 -or $locationId -notmatch '^[0-9]+$') {
        throw 'Access Campus was not found in the database.'
    }

    $accounts = @(
        @{ Username = 'demo_admin'; Role = 'Admin'; Name = 'Demo Admin' },
        @{ Username = 'demo_staff'; Role = 'Supply Personnel'; Name = 'Demo Supply Personnel' },
        @{ Username = 'demo_viewer'; Role = 'Viewer'; Name = 'Demo Viewer' }
    )
    $random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $sha256 = [System.Security.Cryptography.SHA256]::Create()
    try {
        $statements = @('START TRANSACTION;')
        foreach ($account in $accounts) {
            $bytes = New-Object byte[] 12
            $random.GetBytes($bytes)
            $account.Password = [BitConverter]::ToString($bytes).Replace('-', '')
            $hashBytes = $sha256.ComputeHash(
                [System.Text.Encoding]::UTF8.GetBytes($account.Password))
            $hash = [BitConverter]::ToString($hashBytes).Replace('-', '').ToLowerInvariant()
            $statements += "INSERT INTO users (username, password_hash, full_name, role, location_id, active) VALUES ('$($account.Username)', '$hash', '$($account.Name)', '$($account.Role)', $locationId, 1) ON DUPLICATE KEY UPDATE password_hash = VALUES(password_hash), full_name = VALUES(full_name), role = VALUES(role), location_id = VALUES(location_id), active = 1;"
        }
        $statements += 'COMMIT;'
        $sql = $statements -join [Environment]::NewLine
        $sql | & $MySqlExe "--user=$DbUser" $DatabaseName
        if ($LASTEXITCODE -ne 0) { throw 'Could not create demo accounts.' }
    } finally {
        $random.Dispose()
        $sha256.Dispose()
    }

    Write-Output 'Demo credentials (copy them now; running this script again resets the passwords):'
    foreach ($account in $accounts) {
        Write-Output "$($account.Role): $($account.Username) / $($account.Password)"
    }
} finally {
    $env:MYSQL_PWD = $previousPassword
}

# Run locally on Windows, not in a GitHub Actions runner.
# Creates or reuses the same private key and sends it only to GitHub Actions secrets.
$ErrorActionPreference = 'Stop'
$repo = 'Mire94/bounce-ball'
$branch = 'test'
$aliasName = 'bounce-ball-test'
$keyDir = Join-Path $HOME 'BounceBallSigning'
$keyFile = Join-Path $keyDir 'bounce-ball-test.p12'
$certFile = Join-Path $keyDir 'bounce-ball-test.cer'
$pinName = 'BOUNCE_TEST_CERT_SHA256'
$storeSecret = 'BOUNCE_TEST_KEYSTORE_B64'
$passwordSecret = 'BOUNCE_TEST_STORE_PASSWORD'

function Assert-Success([string]$Description) {
    if ($LASTEXITCODE -ne 0) { throw "$Description failed (exit $LASTEXITCODE). No APK has been requested." }
}

# Never overwrite a key: its certificate determines whether Android permits updates.
$gh = Get-Command gh.exe -ErrorAction SilentlyContinue
if (-not $gh) {
    throw 'GitHub CLI is required. Run: winget install --exact --id GitHub.cli ; then reopen PowerShell.'
}
$gh = $gh.Source
& $gh auth status --hostname github.com
if ($LASTEXITCODE -ne 0) {
    & $gh auth login --hostname github.com --web --git-protocol https
    Assert-Success 'GitHub login'
}
$permission = & $gh api "repos/$repo" --jq '.permissions.admin'
Assert-Success 'Repository access check'
if ("$permission".Trim() -ne 'true') {
    throw "Sign in to a GitHub account with administrator access to $repo."
}

$keytool = Get-Command keytool.exe -ErrorAction SilentlyContinue
if ($keytool) {
    $keytool = $keytool.Source
} else {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += (Join-Path $env:JAVA_HOME 'bin\keytool.exe') }
    if ($env:ProgramFiles) { $candidates += (Join-Path $env:ProgramFiles 'Android\Android Studio\jbr\bin\keytool.exe') }
    if ($env:LOCALAPPDATA) { $candidates += (Join-Path $env:LOCALAPPDATA 'Programs\Android Studio\jbr\bin\keytool.exe') }
    $keytool = $candidates | Where-Object { Test-Path $_ } | Select-Object -First 1
}
if (-not $keytool) { throw 'Java keytool was not found. Install a JDK or Android Studio, then run this script again.' }

# A public Actions variable pins the certificate fingerprint. It is safe to show;
# never display the private keystore or its password.
$remotePin = & $gh api "repos/$repo/actions/variables" --paginate --jq '.variables[] | select(.name == "BOUNCE_TEST_CERT_SHA256") | .value'
Assert-Success 'Existing signer check'
$remotePin = ("$remotePin").Trim().ToLowerInvariant()
if ($remotePin -and $remotePin -notmatch '^[0-9a-f]{64}$') {
    throw 'An invalid signing fingerprint is already configured. Do not replace it automatically.'
}
if ($remotePin -and -not (Test-Path $keyFile)) {
    throw "A signing key is already pinned. Restore the ORIGINAL key to $keyFile before continuing. Generating a replacement would break upgrades."
}

$exists = Test-Path $keyFile
if ($exists) {
    Write-Host "Reusing the existing key: $keyFile"
} else {
    Write-Host "Creating a new key in: $keyDir"
    Write-Host 'Choose a password of at least 16 printable ASCII characters. Save it in your password manager.'
}
$securePassword = Read-Host 'Signing key password (hidden)' -AsSecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
try {
    $password = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)
}
try {
    if ($password.Length -lt 16 -or $password -notmatch '^[!-~]{16,}$') {
        throw 'Use at least 16 printable ASCII characters, without spaces.'
    }
    $env:BOUNCE_TEST_STORE_PASSWORD = $password
    if (-not $exists) {
        $confirm = Read-Host 'Confirm password (hidden)' -AsSecureString
        $confirmPtr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($confirm)
        try {
            if ([Runtime.InteropServices.Marshal]::PtrToStringBSTR($confirmPtr) -cne $password) {
                throw 'Passwords do not match.'
            }
        } finally {
            [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($confirmPtr)
            $confirm.Dispose()
        }
        New-Item -ItemType Directory -Force -Path $keyDir | Out-Null
        & $keytool -genkeypair -alias $aliasName -keyalg RSA -keysize 3072 -sigalg SHA256withRSA -validity 12000 -dname 'CN=Bounce Ball Test, O=Bounce Ball' -storetype PKCS12 -keystore $keyFile '-storepass:env' BOUNCE_TEST_STORE_PASSWORD '-keypass:env' BOUNCE_TEST_STORE_PASSWORD
        Assert-Success 'Key generation'
    }
    & $keytool -exportcert -alias $aliasName -storetype PKCS12 -keystore $keyFile '-storepass:env' BOUNCE_TEST_STORE_PASSWORD -file $certFile
    Assert-Success 'Certificate verification'
    $fingerprint = (Get-FileHash -Algorithm SHA256 -Path $certFile).Hash.ToLowerInvariant()
    if ($remotePin -and $fingerprint -cne $remotePin) {
        throw 'This key does not match the pinned signing certificate. Restore the original key; do not rotate it.'
    }
    Write-Host "Public certificate SHA-256: $fingerprint"
    # Pin first so an interrupted upload must resume with the same key.
    if (-not $remotePin) {
        & $gh variable set $pinName --repo $repo --body $fingerprint
        Assert-Success 'Certificate pin'
    }
    [Convert]::ToBase64String([IO.File]::ReadAllBytes($keyFile)) | & $gh secret set $storeSecret --repo $repo
    Assert-Success 'Keystore upload'
    $password | & $gh secret set $passwordSecret --repo $repo
    Assert-Success 'Password upload'
    Write-Host 'Signing credentials configured securely.'
    Write-Host "BACK UP $keyFile and the password separately. Never send either in chat or commit them."
} finally {
    Remove-Item Env:BOUNCE_TEST_STORE_PASSWORD -ErrorAction SilentlyContinue
    $password = $null
    $securePassword.Dispose()
}

# Only changes this specific request file on test. The workflow publishes the
# verified signed APK, then deletes the explicitly obsolete prereleases.
$requestPath = '.github/test-release-request.txt'
$sha = & $gh api "repos/$repo/git/trees/$branch" --jq '.tree[] | select(.path == ".github") | .sha'
Assert-Success 'Test branch lookup'
if (-not $sha) { throw 'Test branch workflow folder not found.' }
$existingSha = & $gh api "repos/$repo/git/trees/$sha" --jq '.tree[] | select(.path == "test-release-request.txt") | .sha'
Assert-Success 'Request file lookup'
$request = "Signed test APK requested at $([DateTime]::UtcNow.ToString('o'))`n"
$content = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($request))
$arguments = @('api', '--method', 'PUT', "repos/$repo/contents/$requestPath", '-f', "branch=$branch", '-f', 'message=Request consistently signed test APK', '-f', "content=$content", '--silent')
if ($existingSha) { $arguments += @('-f', "sha=$existingSha") }
& $gh @arguments
Assert-Success 'Test build request'
Write-Host 'Test build requested. Watch GitHub Actions: https://github.com/Mire94/bounce-ball/actions'
Write-Host 'Do not uninstall your current game until the new signed APK is ready.'

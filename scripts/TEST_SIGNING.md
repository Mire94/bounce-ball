# Signing test APKs

The repository's test-only release workflow uses a single PKCS12 signing key.
It verifies a pinned certificate and a second APK with a greater version code
before publishing. The game name and application ID remain unchanged.

## First-time setup on Windows

1. Install GitHub CLI if needed: `winget install --exact --id GitHub.cli`.
   Reopen PowerShell afterward. Android Studio or a JDK is required.
2. Download and inspect `setup-test-signing.ps1`, then run it in PowerShell.
   Authenticate to GitHub in the browser if prompted.
3. Choose and securely save a password of at least 16 printable ASCII
   characters (without spaces). Never send the password or key in chat.
4. The script creates the encrypted key in
   `%USERPROFILE%\BounceBallSigning\bounce-ball-test.p12`, pins its public
   SHA-256 certificate fingerprint in an Actions variable, and uploads the
   key and password as encrypted repository secrets. It then requests a test
   release by changing only `.github/test-release-request.txt` on `test`.
5. Watch **Actions → Build and publish test APK**. After the verified signed APK
   is published, the workflow deletes the three explicitly obsolete debug-signed
   prereleases. Other releases, source tags and `main` are not deleted.

Back up the keystore file and password separately. The script refuses to
replace an existing pinned certificate with a different key. The key never
belongs in Git or a release asset.

## First-time setup on Android (Termux)

Install Termux from its official F-Droid or GitHub distribution. In Termux:

```bash
pkg update
pkg install gh openjdk-17
gh auth login --hostname github.com --web
gh api -H 'Accept: application/vnd.github.raw+json' \
  'repos/Mire94/bounce-ball/contents/scripts/setup-test-signing.sh?ref=test' > setup-test-signing.sh
bash setup-test-signing.sh
```

Review the script before running it. It uses the same certificate alias, secret
names, repository pin and test-only build request as the Windows script.
Choose **one** device to create the key. If a key has already been pinned, restore
that same encrypted key instead of generating another. Back up
`$HOME/BounceBallSigning/bounce-ball-test.p12` privately before uninstalling
Termux or resetting its app data. Keep the password in your password manager.

## Updates

Install the new consistently signed APK once. An APK signed by an old unrelated
debug key cannot update in place. Uninstalling clears the game's local data.
Subsequent test releases use the same key and increasing internal version codes.
The workflow also verifies a higher-version candidate, but publishes only the
actual release APK. The candidate is not installed on a device by CI.

To request another test build, change `.github/test-release-request.txt` on
`test`. There is no need to run the key setup script again if the secrets
are already configured. Never replace the pin or keystore for ordinary updates.
Local Android Studio debug builds still use Android Studio's separate debug key.

#!/usr/bin/env bash
# Android Termux (or a Linux shell): create/reuse one private APK signing key.
# Run this on your own device, never on a temporary GitHub Actions runner.
set -euo pipefail
export LC_ALL=C
umask 077

repo='Mire94/bounce-ball'
branch='test'
alias_name='bounce-ball-test'
key_dir="$HOME/BounceBallSigning"
key_file="$key_dir/bounce-ball-test.p12"
cert_file="$key_dir/bounce-ball-test.cer"
pin_name='BOUNCE_TEST_CERT_SHA256'

die() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }
clear_password() { unset password confirmation BOUNCE_TEST_STORE_PASSWORD; }
trap clear_password EXIT

for cmd in gh keytool sha256sum base64; do
  command -v "$cmd" >/dev/null || die "Missing $cmd. In Termux run: pkg install gh openjdk-17"
done

if ! gh auth status --hostname github.com; then
  gh auth login --hostname github.com --web --git-protocol https
fi
permission="$(gh api "repos/$repo" --jq '.permissions.admin')"
[[ "$permission" == true ]] || die "Use your GitHub account with admin access to $repo."

remote_pin="$(gh api "repos/$repo/actions/variables" --paginate --jq '.variables[] | select(.name == "BOUNCE_TEST_CERT_SHA256") | .value' | tr '[:upper:]' '[:lower:]')"
if [[ -n "$remote_pin" ]]; then
  [[ "$remote_pin" =~ ^[0-9a-f]{64}$ ]] || die 'Invalid existing certificate pin. Do not replace it.'
  [[ -f "$key_file" ]] || die "A key is already pinned. Restore the ORIGINAL encrypted key to $key_file; do not generate another."
fi

if [[ -f "$key_file" ]]; then
  printf 'Reusing the signing key: %s\n' "$key_file"
else
  printf 'Creating a key in %s\n' "$key_dir"
  printf 'Choose at least 16 printable ASCII characters, no spaces. Save the password in your password manager.\n'
fi
IFS= read -rs -p 'Signing key password (hidden): ' password
printf '\n'
[[ "$password" =~ ^[!-~]{16,}$ ]] || die 'Choose at least 16 printable ASCII characters with no spaces.'
export BOUNCE_TEST_STORE_PASSWORD="$password"

if [[ ! -f "$key_file" ]]; then
  IFS= read -rs -p 'Confirm password (hidden): ' confirmation
  printf '\n'
  [[ "$password" == "$confirmation" ]] || die 'Passwords do not match.'
  unset confirmation
  mkdir -p "$key_dir"
  keytool -genkeypair -alias "$alias_name" -keyalg RSA -keysize 3072 -sigalg SHA256withRSA \
    -validity 12000 -dname 'CN=Bounce Ball Test, O=Bounce Ball' -storetype PKCS12 \
    -keystore "$key_file" -storepass:env BOUNCE_TEST_STORE_PASSWORD -keypass:env BOUNCE_TEST_STORE_PASSWORD
fi

keytool -exportcert -alias "$alias_name" -storetype PKCS12 -keystore "$key_file" \
  -storepass:env BOUNCE_TEST_STORE_PASSWORD -file "$cert_file"
fingerprint="$(sha256sum "$cert_file" | cut -d' ' -f1)"
if [[ -n "$remote_pin" && "$fingerprint" != "$remote_pin" ]]; then
  die 'This key does not match the pinned signer. Restore the original key.'
fi
printf 'Public certificate SHA-256: %s\n' "$fingerprint"
# Pin the fingerprint first, so a failed upload can safely resume with this key.
if [[ -z "$remote_pin" ]]; then
  gh variable set "$pin_name" --repo "$repo" --body "$fingerprint"
fi
base64 -w0 "$key_file" | gh secret set BOUNCE_TEST_KEYSTORE_B64 --repo "$repo"
printf '%s' "$password" | gh secret set BOUNCE_TEST_STORE_PASSWORD --repo "$repo"
clear_password
printf 'Signing secrets configured. BACK UP %s and its password separately.\n' "$key_file"
printf 'Termux app removal or data reset will erase its private home. Never send the key or password in chat.\n'

# Trigger publication only after all signing secrets have been configured.
request_path='.github/test-release-request.txt'
github_tree="$(gh api "repos/$repo/git/trees/$branch" --jq '.tree[] | select(.path == ".github") | .sha')"
[[ -n "$github_tree" ]] || die 'Test branch workflow folder not found.'
existing_sha="$(gh api "repos/$repo/git/trees/$github_tree" --jq '.tree[] | select(.path == "test-release-request.txt") | .sha')"
content="$(printf 'Signed test APK requested at %s UTC\n' "$(date -u +'%Y-%m-%dT%H:%M:%S')" | base64 -w0)"
args=(api --method PUT "repos/$repo/contents/$request_path" --silent
      -f "branch=$branch" -f 'message=Request consistently signed test APK' -f "content=$content")
if [[ -n "$existing_sha" ]]; then
  args+=(-f "sha=$existing_sha")
fi
gh "${args[@]}"
printf 'Test build requested: https://github.com/Mire94/bounce-ball/actions\n'
printf 'Do not uninstall the current game until the new signed APK is ready.\n'

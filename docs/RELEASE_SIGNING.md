# ALO V8 stable release signing

The workflow produces a debug APK only until a persistent signing keystore is configured. A debug key generated on GitHub-hosted runners is not stable and must not be used for update releases.

## Create a permanent upload key (Android / Termux)

1. Install Termux from its official F-Droid or GitHub distribution.
2. Run:

```sh
pkg update
pkg install openjdk-17 coreutils
keytool -genkeypair -v -keystore alo-v8-release.jks -alias alo-v8 -keyalg RSA -keysize 2048 -validity 10000
```

3. Choose strong passwords locally. Do not send passwords or the keystore to anyone in chat. Keep two secure offline backups of `alo-v8-release.jks`.
4. Encode the keystore:

```sh
base64 -w 0 alo-v8-release.jks
```

## Add GitHub Actions secrets

In the repository, open **Settings → Secrets and variables → Actions → New repository secret** and create:

- `ALO_KEYSTORE_BASE64`: the complete base64 output from the previous command
- `ALO_KEYSTORE_PASSWORD`: the keystore password
- `ALO_KEY_ALIAS`: `alo-v8` (or the alias chosen above)
- `ALO_KEY_PASSWORD`: the key password

Do not commit the keystore, base64 data, or passwords to the repository.

## Result

After all four secrets are present, the workflow runs unit tests and creates `app-release.apk` signed with the persistent key. Until then, it deliberately produces only a debug APK. Keep the same keystore and alias for every future update; losing them prevents signing compatible updates.

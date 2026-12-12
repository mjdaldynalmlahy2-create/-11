# Firebase Setup — مصاريف العائلة (v2.0.0)

- **Firebase Project ID**: `gen-lang-client-0764072527`
- **Firestore Database ID**: `ai-studio-android-2259dac5-1286-466f-8126-7051a6b96d59` (configured in `app/src/main/res/values/firebase_applet_config.xml`)
- **Application ID**: `com.aistudio.familyexpenses.mjkxqr`
- **Google Sign-In**: Enabled via Jetpack Credential Manager using `R.string.default_web_client_id` generated from `app/google-services.json`.
- **Security Rules**: Defined in `/firestore.rules` matching `/firebase-blueprint.json` and verified against the local Firestore emulator via `/firestore.test.js`.

## Required Google Sign-In signing certificate

The release keystore configured in GitHub Actions currently has this SHA-1 certificate fingerprint:

`55:64:7E:B0:66:65:03:81:FF:E6:CC:AC:88:B0:41:94:18:64:34:29`

Register this SHA-1 on the Android app in Firebase Project Settings for package `com.aistudio.familyexpenses.mjkxqr`, then download a fresh `google-services.json` and replace `app/google-services.json`.

Do not manually edit only the `certificate_hash` value in the JSON. Firebase/Google Cloud must have the Android OAuth client registered for this certificate. The release workflow checks the SHA-1 match before it can publish an APK.

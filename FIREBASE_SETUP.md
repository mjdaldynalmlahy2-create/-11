# Firebase Setup — مصاريف العائلة (v2.0.0)

- **Firebase Project ID**: `gen-lang-client-0764072527`
- **Firestore Database ID**: `ai-studio-android-2259dac5-1286-466f-8126-7051a6b96d59` (configured in `app/src/main/res/values/firebase_applet_config.xml`)
- **Application ID**: `com.aistudio.familyexpenses.mjkxqr`
- **Google Sign-In**: Enabled via Jetpack Credential Manager using `R.string.default_web_client_id` generated from `app/google-services.json`.
- **Security Rules**: Defined in `/firestore.rules` matching `/firebase-blueprint.json` and verified against the local Firestore emulator via `/firestore.test.js`.

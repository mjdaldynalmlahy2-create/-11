# Architectural Decisions — مصاريف العائلة (v2.0.0)

1. **Offline-First Local Authority (Room + FTS4)**:
   - Room is the single source of truth for all UI rendering.
   - `ExpenseFtsEntity` uses `@Fts4(contentEntity = ExpenseEntity::class)` rather than FTS5 for broad SQLite compatibility down to `minSdk = 24`.

2. **Authentication & Cloud Backend (Firebase Auth via Credential Manager + Firestore)**:
   - Strictly uses Google Sign-In via Jetpack `CredentialManager` (`GetGoogleIdOption` + `GetSignInWithGoogleOption`) without `signInAnonymously()` or password auth.
   - Connects to the named Firestore database (`R.string.firestore_database_id`) provisioned via Firebase Tools, with zero-trust rules enforcing per-family membership (`memberUids`) and per-document `readableByUids` visibility (preventing viewers from reading hidden expenses).

3. **Monetary Precision**:
   - All monetary values in Room, Firestore, calculations, and budgets are stored as integer minor units (`Long`, `amount * 100`).

4. **Pure-Kotlin OOXML & Arabic RTL PDF Generation**:
   - Spreadsheet export/import implements OOXML (`.xlsx` two sheets: `المصاريف` + `الذمم والديون`) directly with `ZipOutputStream`/`XmlPullParser` and CSV fallback, avoiding heavy Apache POI method-count bloat.
   - Arabic PDF generation uses `android.graphics.pdf.PdfDocument` + RTL `StaticLayout`.

5. **Play Policy & Runtime Safety**:
   - Photo attachments use zero-permission Android Photo Picker (`ActivityResultContracts.PickVisualMedia`), while Camera (`CAMERA`), Voice (`RECORD_AUDIO`), and Notifications (`POST_NOTIFICATIONS`) request permissions cleanly at runtime only when invoked.
   - App Lock, PIN hashing encrypted via `AndroidKeyStore` AES-GCM, Biometric confirmation, `FLAG_SECURE`, and persistent 3-attempt lockout protect sensitive actions.

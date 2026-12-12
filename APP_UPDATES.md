# نظام التحديث التلقائي المباشر لتطبيق «مصاريف العائلة» (GitHub Releases)

يعتمد التطبيق نظام تحديث ذاتي مباشر بصيغة APK من خلال **GitHub Releases** (دون Google Play)، مع التحقق الصارم من سلامة الملف وتطابق التوقيع الرقمي لضمان بقاء جميع البيانات والمصروفات والمرفقات والإعدادات دون أي فقدان.

---

## 1. آلية عمل التحديث داخل التطبيق

1. **التحقق التلقائي عند الفتح**:
   عند فتح التطبيق، يتحقق `AppUpdater` تلقائياً من الملف:
   ```text
   https://github.com/mjdaldynalmlahy2-create/-11/releases/latest/download/update.json
   ```
2. **التحقق اليدوي من الإعدادات**:
   في `الإعدادات الشاملة ← تحديثات التطبيق` يوجد زر **«التحقق من وجود تحديث»** مع عرض رقم الإصدار الحالي وحالة التحديث.
3. **عرض نافذة التحديث**:
   إذا كان `remote.versionCode > BuildConfig.VERSION_CODE` تظهر نافذة `AppUpdateDialog` تعرض رقم الإصدار الجديد والملاحظات وزر **«تحديث الآن»**.
4. **التنزيل والتحقق الأمني الصارم**:
   - يقتصر التنزيل وإعادة التوجيه (`HTTP 301/302/307/308`) على نطاقات `https://github.com` و`https://*.githubusercontent.com` فقط.
   - يُحفظ الملف مؤقتاً داخل مجلد معزول `cacheDir/updates/`.
   - يتم التحقق من:
     1. تطابق بصمة **SHA-256** لملف الـ APK بالكامل.
     2. تطابق **اسم الحزمة** (`com.aistudio.familyexpenses.mjkxqr`).
     3. أن `versionCode` داخل ملف الـ APK يطابق الإصدار المعلن وأكبر من الإصدار المثبت.
     4. **تطابق شهادة التوقيع الرقمي (Signing Certificate SHA-256)** بين ملف الـ APK الجديد والتطبيق المثبت فعلياً على الهاتف، مما يمنع أي تثبيت بمفتاح مختلف أو تالف.
5. **التثبيت وحفظ البيانات**:
   - يتحقق التطبيق من إذن `REQUEST_INSTALL_PACKAGES` (ويفتح صفحة السماح في إعدادات النظام تلقائياً عند الحاجة).
   - يُشغّل مثبت Android الرسمي عبر `FileProvider` (`${applicationId}.fileprovider`).
   - لأن الترقية تتم على نفس `applicationId` ونفس مفتاح التوقيع `upload` وبرقم `versionCode` أعلى، يحتفظ نظام Android تلقائياً بقاعدة بيانات **Room**، وملفات **المرفقات** (`filesDir`)، وإعدادات **DataStore**، وجلسة **Firebase Auth**.

---

## 2. إنشاء مفتاح التوقيع الإنتاجي الثابت (يُنفّذ مرة واحدة على جهازك)

> **تحذير أمني:** لا ترفع ملف `.jks` ولا كلمات المرور داخل GitHub Repository أو الكود إطلاقاً.

نفّذ الأمر التالي على جهازك (Laptop/PC) لإنشاء مفتاح الإنتاج الثابت باسم alias مطابق لإعداد `app/build.gradle.kts` (`upload`):

```bash
keytool -genkeypair -v \
  -keystore family-expenses-upload.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -storetype PKCS12 \
  -dname "CN=Majd Almalhy, O=FamilyExpenses, L=Sanaa, C=YE"
```

### حفظ نسخة احتياطية آمنة
1. احتفظ بنسخة مشفرة من ملف `family-expenses-upload.jks` وكلمتي المرور (`STORE_PASSWORD` و`KEY_PASSWORD`) في مدير كلمات مرور موثوق + وحدة تخزين خارجية آمنة.
2. لا تغيّر هذا المفتاح أبداً بعد تثبيت النسخة الأولى على الهاتف، لأن Android يرفض ترقية التطبيق إذا تغيّر مفتاح التوقيع.

### استخراج قيمة Base64 لإضافتها في GitHub Secrets
على Linux / macOS:
```bash
base64 -w 0 family-expenses-upload.jks
```
على Windows PowerShell:
```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("family-expenses-upload.jks")) | Set-Clipboard
```

---

## 3. إعداد GitHub Secrets

من صفحة المستودع على GitHub:
**Settings ← Secrets and variables ← Actions ← New repository secret**

أضف المتغيرات التالية:
| الاسم | الوصف |
|---|---|
| `KEYSTORE_BASE64` | النص الناتج من تحويل ملف `.jks` إلى Base64 |
| `STORE_PASSWORD` | كلمة مرور الـ Keystore |
| `KEY_PASSWORD` | كلمة مرور المفتاح (`upload`) |
| `GOOGLE_SERVICES_JSON_BASE64` | *(اختياري)* نسخة Base64 من `app/google-services.json` لربط Firebase أثناء البناء السحابي |

---

## 4. خطوات إصدار نسخة جديدة مستقبلاً (الإجراء الدائم)

كلما أضفت ميزة أو أصلحت مشكلة:

1. افتح `app/build.gradle.kts` وارفع `versionCode` (مثلاً من `20000` إلى `20100`) وحدّث `versionName` (مثلاً `"2.1.0"`).
   - **تذكير:** لا تغيّر `applicationId` أو `namespace` أو `signingConfigs` أبداً.
2. ادفع التغييرات مع Tag يبدأ بـ `v` (مثلاً `v2.1.0`):
   ```bash
   git add .
   git commit -m "Release v2.1.0"
   git tag v2.1.0
   git push origin main --tags
   ```
   *(أو شغّل Workflow **`Release Signed APK`** يدوياً من تبويب Actions مع إدخال ملاحظات الإصدار).*
3. يقوم Workflow `.github/workflows/release-apk.yml` تلقائياً بما يلي:
   - تشغيل جميع اختبارات الوحدة (`:app:testDebugUnitTest`).
   - فك تشفير مفتاح التوقيع مؤقتاً وبناء `app-release.apk` موقّعاً.
   - فحص التوقيع عبر `apksigner` واستخراج بصمة الشهادة وبصمة `SHA-256`.
   - إنشاء ملف `update.json` ورفعه مع ملف الـ APK الموقّع إلى **GitHub Releases**.
4. عند فتح التطبيق على الهاتف، سيكتشف النسخة الجديدة تلقائياً ويعرض تفاصيلها مع زر **«تحديث الآن»**.

---

## 5. تنسيق ملف `update.json` المولّد تلقائياً

```json
{
  "packageId": "com.aistudio.familyexpenses.mjkxqr",
  "versionCode": 20100,
  "versionName": "2.1.0",
  "releaseNotes": "تحسينات وميزات جديدة",
  "apkUrl": "https://github.com/mjdaldynalmlahy2-create/-11/releases/download/v2.1.0/family-expenses-2.1.0.apk",
  "sha256": "<64-hex-chars>",
  "signingCertSha256": "<64-hex-chars>",
  "mandatory": false,
  "publishedAt": "2026-12-11T12:00:00Z",
  "sizeBytes": 25000000
}
```

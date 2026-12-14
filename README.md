# مصاريف العائلة — Family Expenses (v2.0.3)

تطبيق أندرويد لإدارة مصاريف العائلة، يعمل دون اتصال أولاً (Offline-First) مع مزامنة سحابية اختيارية عبر Firebase.

- **المنصة:** Android أصلي (Kotlin + Jetpack Compose)
- **معرّف الحزمة:** `com.aistudio.familyexpenses.mjkxqr`
- **minSdk:** 24 · **targetSdk / compileSdk:** 36
- **قاعدة البيانات المحلية:** Room (FTS4 للبحث النصي)
- **الواجهة:** Jetpack Compose، عربية RTL بالكامل

---

## 1. بنية المستودع

```
app/                                   وحدة تطبيق Android
  src/main/java/com/example/
    core/
      ai/            خدمة التخصيص بالذكاء الاصطناعي (مقترحات ودمج الأزرار)
      audio/         مؤثرات صوتية وإدارة النغمات
      common/        أدوات مشتركة (تنسيق التواريخ، الأموال، المرفقات، الإعدادات)
      database/      Room: Entities, Daos, AppDatabase, AppMigrations
      network/       طبقة Firestore (مستندات العضو/الدعوة/المصاريف)
      security/      قفل التطبيق، PIN، القياسات الحيوية، Keystore، الحظر
      sync/          محرك المزامنة، لقطة الأساس (base snapshot) لدمج الحقول
    data/            FamilyExpensesRepository — مصدر الحقيقة الموحّد
    domain/          حسابات الميزانية، الاستيراد/التصدير (XLSX/CSV/PDF/JSON)
    ui/
      viewmodel/     MainViewModel + DashboardModels (نماذج الحالة والواجهة)
      screens/       شاشات Compose
      components/    مكوّنات ورسوم بيانية
  src/test/          اختبارات وحدة (JVM)
  src/androidTest/   اختبارات أجهزة (instrumentation)

.github/workflows/   CI: بناء أندرويد، قواعد Firestore، التحقق من التوقيع، الإصدارات
firestore.rules      قواعد أمان Firestore (عضوية العائلة + readableByUids)
firestore.test.js    اختبارات القواعد على Firebase Emulator
samples/             بيانات عرض (نسخة احتياطية لسنة كاملة) للاستيراد التجريبي
gradle/libs.versions.toml   كتالوج الإصدارات المركزي
DECISIONS.md         قرارات معمارية موثّقة
SECURITY_*.md        تقارير الأمان والجودة السابقة
APP_UPDATES.md       إعداد التحديث التلقائي عبر GitHub Releases
FIREBASE_SETUP.md    خطوات ربط Firebase وبصمة شهادة Google Sign-In
```

---

## 2. البناء محلياً

### المتطلبات
- JDK 17 أو أحدث (يُستخدم toolchain المضبوط في Gradle)
- Android SDK مع منصة API 36
- اتصال بالشبكة لتنزيل الاعتماديات

### الخطوات

```bash
# 1) ملف إعداد Firebase (غير مُتتبَّع في Git لأسباب أمنية)
cp /path/to/google-services.json app/google-services.json

# 2) البناء التصحيحي
./gradlew :app:assembleDebug

# 3) اختبارات الوحدة
./gradlew :app:testDebugUnitTest

# 4) ملف APK
# app/build/outputs/apk/debug/app-debug.apk
```

### إعداد توقيع الإصدار
ملف المفتاح لا يُرفع إلى المستودع أبداً (`*.jks`, `*.keystore`, `key.properties` مستثناة في `.gitignore`).
مرّر مسار المفتاح عبر متغيرات البيئة:

| المتغير | الوصف |
|---|---|
| `KEYSTORE_PATH` | مسار ملف JKS (افتراضي: `my-upload-key.jks` في جذر المشروع) |
| `STORE_PASSWORD` | كلمة مرور ملف المفتاح |
| `KEY_ALIAS` | اسم الـ alias (افتراضي: `upload`) |
| `KEY_PASSWORD` | كلمة مرور المفتاح |

> **مهم:** استخدم المفتاح نفسه في كل إصدار، وإلا رفض Android التحديث فوق النسخة المثبتة.

---

## 3. أسرار GitHub Actions

أضِفها من: **Settings → Secrets and variables → Actions → New repository secret**

| السر | الغرض |
|---|---|
| `GOOGLE_SERVICES_JSON` | محتوى `google-services.json` كاملاً؛ يُحقن وقت البناء فقط ولا يُخزَّن في Git |
| `ANDROID_KEYSTORE_BASE64` | ملف JKS بعد تحويله إلى Base64 |
| `ANDROID_KEYSTORE_PASSWORD` | كلمة مرور ملف JKS |
| `ANDROID_KEY_ALIAS` | اسم الـ alias داخل الملف |
| `ANDROID_KEY_PASSWORD` | كلمة مرور المفتاح |

سير العمل `android-build.yml` يفشل برسالة واضحة إذا كان `GOOGLE_SERVICES_JSON` مفقوداً.

### اختبارات قواعد Firestore محلياً

```bash
npm install
npm run test:firestore
```

---

## 4. الصلاحيات المطلوبة ولماذا

كل الصلاحيات تُطلب **وقت الاستخدام فقط**، ولا يوجد طلب صلاحية عند أول تشغيل.

| الصلاحية | السبب | سلوك الرفض |
|---|---|---|
| `INTERNET` | المزامنة السحابية والتحديثات | يعمل التطبيق محلياً دون مزامنة |
| `ACCESS_NETWORK_STATE` | تمييز وضع عدم الاتصال قبل محاولة المزامنة | تُعرض حالة «دون اتصال» |
| `CAMERA` | تصوير إيصال وإرفاقه بمصروف | زر التصوير يعرض تنبيهاً؛ إرفاق الصور من المعرض يبقى متاحاً |
| `RECORD_AUDIO` | ملاحظة صوتية مرتبطة بمصروف | تُلغى الملاحظة الصوتية فقط |
| `VIBRATE` | تنبيهات لمسية اختيارية | تُلغى الاهتزازات |
| `POST_NOTIFICATIONS` | تذكير المزامنة وتنبيهات الميزانية (Android 13+) | تُلغى التنبيهات، ويبقى التذكير داخل التطبيق |
| `RECEIVE_BOOT_COMPLETED` | إعادة جدولة تذكيرات المزامنة بعد إعادة التشغيل | يبقى التذكير عند فتح التطبيق |
| `REQUEST_INSTALL_PACKAGES` | تثبيت تحديث APK عبر `PackageInstaller` الرسمي | يظل التحديث اليدوي ممكناً من GitHub Releases |
| `USE_BIOMETRIC` | فتح قفل التطبيق بالبصمة | يُستخدم PIN بديلاً |

الصور تُختار افتراضياً عبر **Photo Picker** الذي لا يحتاج أي صلاحية.

---

## 5. نموذج البيانات والمزامنة

- **Room هو مصدر الحقيقة للواجهة.** كل الشاشات تقرأ من تدفقات Room، لا من الشبكة مباشرة.
- **المبالغ** تُخزَّن كأعداد صحيحة بالوحدة الصغرى (`Long`، أي `amount * 100`) لتجنّب أخطاء الفاصلة العائمة.
- **المزامنة:** كل تعديل محلي يُسجَّل في `SyncOpEntity` ويُدفع إلى Firestore عند توفر الشبكة.
- **الدمج على مستوى الحقل:** عند تعارض نسختين، يقارن `SyncEngine` كل حقل مع *لقطة الأساس* (`ExpenseBaseSnapshot`) لتحديد من عدّل الحقل فعلياً، بدل تغليب نسخة كاملة على الأخرى. حقول مختلفة تُدمج معاً؛ والحقل نفسه المعدَّل من الطرفين يُسجَّل كتعارض ظاهر للمستخدم.
- **الترحيلات:** مخطط Room مُصدَّر (`exportSchema = true`) وإصدار قاعدة البيانات 2 مع ترحيل `1→2` مضاف في `AppMigrations.kt`. أي تغيير في الجداول يتطلب ترحيلاً جديداً واختبار ترقية.

---

## 6. الأمان

- **قواعد Firestore** تفرض العضوية عبر `memberUids`، وتقيّد القراءة بمستندات العائلة، وتدعم `readableByUids` لإخفاء مصاريف معينة عن أدوار المشاهدة. الاختبارات في `firestore.test.js`.
- **قفل التطبيق:** PIN مُجزّأ بـ PBKDF2-HMAC-SHA256 بملح لكل كلمة، ثم مشفّر بـ AES-GCM عبر Android Keystore، مع قفل مؤقت بعد 3 محاولات فاشلة و`FLAG_SECURE`.
- **كلمة مرور الدخول الخاص** لم تعد ثابتة في الشيفرة: يعيّنها المستخدم على جهازه (8 أحرف على الأقل)، ولا يُقبل الدخول الخاص قبل تعيينها.
- **استيراد Excel** محمي بحدود صارمة: 32 MiB للملف، 100,000 صف، 512 عموداً، 512 مكوّن ZIP، 16 MiB لكل مكوّن بعد الفك، و24 MiB إجمالاً.
- **التحديث الذاتي** يتحقق من إعادة التوجيه، وبصمة SHA-256، واسم الحزمة، ورقم الإصدار، وتطابق شهادة التوقيع قبل فتح جلسة التثبيت.

---

## 7. بيانات العرض التجريبية

`samples/demo_full_year_backup.json` نسخة احتياطية لسنة كاملة (12 شهراً) قابلة للاستيراد من داخل التطبيق:
**المزيد → النسخ الاحتياطي والاستعادة → استيراد من ملف**.

تُستخدم أيضاً في اختبار `DemoDataGeneratorTest` للتحقق من سلامة صيغة النسخة الاحتياطية.

---

## 8. حالة التحقق

| العنصر | الحالة |
|---|---|
| اختبارات قواعد Firestore (Emulator) | ✅ 8 ناجحة / 0 فاشلة |
| فحص اعتماديات npm (`package-lock.json`) | ✅ 634 حزمة، 0 نتائج حاجزة (9 نتائج متوسطة في أدوات `firebase-tools` التطويرية فقط) |
| مكتبات Maven المباشرة (53 مكتبة) | ✅ 0 نتائج — 39 بإصدار مثبّت + 14 مستخرجة من `compose-bom` و`firebase-bom` |
| التبعيات العابرة لـ Gradle | ⚠️ **غير مغطاة هنا**: تحتاج `gradle.lockfile`. شغّل مسار `Gradle dependency lockfiles` في CI ثم أضف الملفات للمستودع |
| بناء Android واختبارات الأجهزة | ⚠️ يجب تشغيله على بيئة بها Android SDK |

### تغطية فحص الاعتماديات — بصراحة

الفحص الآلي لا يقرأ سكربتات Gradle مباشرة. لذلك:

- **مغطّى:** حزم npm عبر `package-lock.json`، وكل مكتبات Maven المباشرة المعلنة في `gradle/libs.versions.toml` (بما فيها الإصدارات التي يحكمها BOM، استُخرجت من POM المنشور).
- **غير مغطّى بعد:** مئات التبعيات العابرة التي يحلّها Gradle. هذه تحتاج `gradle.lockfile` مولّداً من رسم بياني محلول فعلياً.
- **كيف تُغلق الفجوة:** `.github/workflows/gradle-lockfiles.yml` يولّد الملفات داخل CI (حيث Android SDK متوفر) ويرفعها كـ artifact. بعد إضافتها للمستودع يصبح الفحص الآلي شاملاً لشجرة Gradle.

> لا تعتبر التبعيات العابرة لـ Gradle مفحوصة قبل إضافة `gradle.lockfile` للمستودع.

لا تعتمد إصداراً إنتاجياً قبل نجاح بناء Android واختبار الانضمام بحساب جديد، والعضو المحظور، والتزامن بين أكثر من جهاز، وسيناريو فشل الشبكة.

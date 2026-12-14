// قيود على classpath أدوات البناء (AGP/Kotlin/KSP).
//
// لماذا هنا وليس في app/build.gradle.kts؟
//   هذه التبعيات لا تُشحن داخل APK، بل تُحلّ على آلة البناء، ويرصدها فحص
//   الاعتماديات عبر buildscript-gradle.lockfile الجذري. كشف الفحص 7 ثغرات
//   حرجة/عالية في AGP 9.1.1: bouncycastle 1.79 (GOST keystream، تجاوز Name
//   Constraints)، guava 33.3.1 (فك تسلسل)، jose4j 0.9.5 (DoS)، jdom2 2.0.6 (XXE).
//   القواعد غير مشروطة لأن AGP يدير الإصدارات فيكون requested.version فارغاً.
buildscript {
  configurations.all {
    resolutionStrategy.eachDependency {
      if (requested.group == "org.bouncycastle") {
        useVersion("1.85")
      }
      if (requested.group == "com.google.guava" && requested.name == "guava") {
        useVersion("33.7.2-jre")
      }
      if (requested.group == "org.bitbucket.b_c" && requested.name == "jose4j") {
        useVersion("0.9.6")
      }
      if (requested.group == "org.jdom" && requested.name == "jdom2") {
        useVersion("2.0.6.1")
      }
      if (requested.group == "org.apache.commons" && requested.name == "commons-lang3") {
        useVersion("3.18.0")
      }
    }
  }
}

// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.secrets) apply false
  alias(libs.plugins.google.services) apply false
}

// ---------------------------------------------------------------------------
// أداة جودة حقيقية على مستوى الجذر: ktlint CLI.
//
// لماذا هنا؟ ملف الجذر لم يكن يعلن أي اعتمادية مشروع (إضافات apply false فقط)،
// فلا يُنشئ Gradle له configuration قابلة للحل ولا يُخرج gradle.lockfile،
// ويرجع فحص الاعتماديات "incomplete" رغم فحصه buildscript-gradle.lockfile.
// إعلان ktlint هنا يُنشئ configuration مشروع حقيقية (ktlintCli) فيصبح للجذر
// ملف قفل فعلي يُفحص أمنياً، ونحصل في الوقت نفسه على فاحص تنسيق Kotlin:
//   ./gradlew ktlintCheck
// ملاحظة: المهمة غير موصولة بـ check عن قصد حتى لا يُفشل بناء قائم على
// مخالفات تنسيق قديمة قبل معالجتها تدريجياً.
// ---------------------------------------------------------------------------
val ktlintCli: Configuration by configurations.creating {
  isCanBeConsumed = false
  isCanBeResolved = true
  description = "ktlint CLI used by the ktlintCheck task (locked and scanned)."
}

dependencies {
  add(ktlintCli.name, libs.ktlint.cli)
}

tasks.register<JavaExec>("ktlintCheck") {
  group = "verification"
  description = "Checks Kotlin code style with ktlint."
  classpath = ktlintCli
  mainClass.set("com.pinterest.ktlint.Main")
  args("app/src/**/*.kt", "!**/build/**")
}

// يحلّ configuration الأداة دون تشغيل الفحص، حتى يكتب --write-locks ملف القفل
// الجذري داخل مسار CI (buildEnvironment وحده لا يحلّ تهيئات المشروع الجذر).
tasks.register("resolveQualityTooling") {
  group = "verification"
  description = "Resolves the ktlint configuration so dependency locking records it."
  doLast {
    logger.lifecycle("ktlint CLI artifacts resolved: ${ktlintCli.files.size}")
  }
}

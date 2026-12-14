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

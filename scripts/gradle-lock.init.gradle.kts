// سكربت تهيئة Gradle (init script) لتوليد ملفات قفل الاعتماديات (dependency lockfiles).
//
// الاستخدام (محلياً أو في CI):
//   ./gradlew --init-script scripts/gradle-lock.init.gradle.kts :app:dependencies --write-locks
//
// لماذا init script وليس تغييراً في build.gradle.kts؟
//   - لا يُفعّل القفل في البناء العادي، فلا يكسر `assembleDebug` إن لم توجد lockfiles بعد.
//   - يُستخدم فقط عند الحاجة إلى توليد القفل أو فحص الاعتماديات.
//
// المخرجات: app/gradle.lockfile و buildscript-gradle.lockfile (حسب الإصدار)،
// وهي صيغة يدعمها OSV-Scanner فيغطي بذلك شجرة Maven/Gradle كاملة بما فيها
// الاعتماديات العابرة، لا المكتبات المباشرة فقط.

gradle.projectsLoaded {
    allprojects {
        dependencyLocking {
            // اقفل كل التهيئات القابلة للحل بحيث يغطي القفل التبعيات العابرة أيضاً.
            lockAllConfigurations()
        }
    }
}

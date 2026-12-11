package com.example

import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class TestFamilyExpensesApp : FamilyExpensesApp() {
    override fun onCreate() {
        if (FirebaseApp.getApps(this).isEmpty()) {
            val initialized = runCatching { FirebaseApp.initializeApp(this) }.getOrNull()
            if (initialized == null) {
                val options = FirebaseOptions.Builder()
                    .setProjectId("test-robolectric-project")
                    .setApplicationId("1:123456789000:android:robolectrictest")
                    .setApiKey("test-only-robolectric-placeholder")
                    .build()
                FirebaseApp.initializeApp(this, options)
            }
        }
        super.onCreate()
    }
}

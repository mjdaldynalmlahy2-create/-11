package com.example

import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

/**
 * Supplies an isolated Firebase app configuration for Robolectric. The test
 * suite exercises local UI and data plumbing only; it must not contact a live
 * Firebase project.
 */
class TestFirebaseApplication : FamilyExpensesApp() {
    override fun onCreate() {
        if (FirebaseApp.getApps(this).isEmpty()) {
            val options = FirebaseOptions.Builder()
                .setApplicationId("1:123456789012:android:1234567890abcdef")
                .setApiKey("robolectric-test-api-key")
                .setProjectId("family-expenses-robolectric")
                .build()
            FirebaseApp.initializeApp(this, options)
        }
        super.onCreate()
    }
}

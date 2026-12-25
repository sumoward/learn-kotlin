// Illustrative Android dependency excerpt, not included in settings.gradle.kts.
// A separate Android host would consume the core model/state from ../src.
// Plugins (com.android.application, org.jetbrains.kotlin.android,
// org.jetbrains.kotlin.plugin.compose, com.google.devtools.ksp for Room)
// are declared in the Android Studio project that hosts this module.
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.room:room-runtime:2.7.0")
    ksp("androidx.room:room-compiler:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}

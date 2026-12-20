// JVM core + console demo. The Android Compose UI lives in app/ and is built
// with Android Studio (it needs the Android SDK); everything it renders is
// the tested core in src/main.
plugins {
    kotlin("jvm") version "2.1.21"
    application
}

repositories { mavenCentral() }

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    testImplementation(kotlin("test-junit5"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application { mainClass.set("ie.ward.routine.MainKt") }

kotlin { jvmToolchain(21) }

tasks.test { useJUnitPlatform() }

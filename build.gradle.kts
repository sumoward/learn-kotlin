// JVM core + console demo. The Android excerpts in app/ are not built here.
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

tasks.named<JavaExec>("run") { standardInput = System.`in` }

kotlin { jvmToolchain(21) }

tasks.test { useJUnitPlatform() }

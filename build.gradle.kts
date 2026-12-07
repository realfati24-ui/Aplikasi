plugins {
    kotlin("jvm") version "2.0.21"
    id("org.jetbrains.compose") version "1.7.3"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
}

repositories {
    google()
    mavenCentral()
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
}

kotlin { jvmToolchain(17) }

compose.desktop {
    application {
        mainClass = "com.jayden.motionstudio.MainKt"
        nativeDistributions {
            targetFormats(org.jetbrains.compose.desktop.application.dsl.TargetFormat.Exe)
            packageName = "Jayden Motion Studio"
            packageVersion = "0.3.0"
            description = "Jayden Motion Studio - Desktop"
            vendor = "Jayden Studio"
            windows {
                console = false
                menuGroup = "Jayden Studio"
                shortcut = true
            }
        }
    }
}

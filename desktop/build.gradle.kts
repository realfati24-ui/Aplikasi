plugins {
    id("org.jetbrains.kotlin.jvm")
    application
}

kotlin { jvmToolchain(17) }

application {
    mainClass.set("com.jayden.motionstudio.desktop.MainKt")
    applicationName = "Jayden Motion Studio"
}

// Reuse the Android project's original effect data and shader assets in the desktop package.
sourceSets {
    main {
        resources.srcDir("../app/src/main/assets")
    }
}

tasks.jar {
    manifest { attributes["Main-Class"] = application.mainClass.get() }
    archiveFileName.set("JaydenMotionStudio.jar")
}

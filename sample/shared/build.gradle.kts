import com.mikepenz.gradle.tasks.VersionTask
import com.mikepenz.gradle.utils.readPropertyOrElse

plugins {
    id("com.mikepenz.convention.kotlin-multiplatform")
    id("com.mikepenz.convention.compose")
    id("com.mikepenz.aboutlibraries.plugin")
}

val generateVersion = tasks.register<VersionTask>("generateVersion") {
    packageString.set("com.mikepenz.aboutlibraries.sample")
    version.set(providers.gradleProperty("VERSION_NAME"))
    store(resources)
    into(layout.buildDirectory.dir("generated-version/kotlin/"))
}

composeCompiler {
    stabilityConfigurationFiles.addAll(
        rootProject.layout.projectDirectory.file("stability_config.conf"),
    )
    reportsDestination = layout.buildDirectory.dir("compose_compiler")
    metricsDestination = layout.buildDirectory.dir("compose_compiler")
}

kotlin {
    // No JS test sources exist here; skip provisioning the unmaintained karma toolchain.
    js {
        browser {
            testTask { enabled = false }
        }
    }

    applyDefaultHierarchyTemplate()

    android {
        namespace = "com.mikepenz.aboutlibraries.sample.shared"
        compileSdk {
            val (major, minor) = baseLibs.versions.compileSdk.get().split(".").map { it.toInt() }.let { it[0] to it.getOrElse(1) { 0 } }
            version = release(major) { minorApiLevel = minor }
        }
        minSdk = project.readPropertyOrElse("com.mikepenz.android.minSdk", baseLibs.versions.minSdk.get(), null)?.toInt()
        experimentalProperties["android.experimental.kmp.enableAndroidResources"] = true
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(generateVersion)
        }
        commonMain.dependencies {
            api(project(":aboutlibraries-core"))
            implementation(project(":aboutlibraries-compose-m2"))
            implementation(project(":aboutlibraries-compose-m3"))

            implementation(baseLibs.jetbrains.compose.foundation)
            implementation(baseLibs.jetbrains.compose.runtime)
            implementation(baseLibs.jetbrains.compose.ui)
            implementation(baseLibs.jetbrains.compose.ui.util)
            implementation(baseLibs.jetbrains.compose.components.resources)
            implementation(baseLibs.jetbrains.compose.material)
            implementation(baseLibs.jetbrains.compose.material3)

            implementation(baseLibs.jetbrains.compose.material.icons.extended)
        }
    }
}

compose.resources {
    packageOfResClass = "com.mikepenz.aboutlibraries.sample.shared.resources"
}

aboutLibraries {
    export {
        outputPath = file("src/commonMain/composeResources/files/aboutlibraries.json")
        prettyPrint = true
    }
    library {
        duplicationMode = com.mikepenz.aboutlibraries.plugin.DuplicateMode.MERGE
    }
}

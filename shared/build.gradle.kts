plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

/** Writes `.env` into the code as the object `Env`, with every name `.env.example` lists. */
val env by tasks.registering {
    val root = rootProject.layout.projectDirectory
    val example = providers.fileContents(root.file(".env.example")).asText
    val mine = providers.fileContents(root.file(".env")).asText.orElse("")
    val output = layout.buildDirectory.dir("generated/env")
    inputs.property("example", example)
    inputs.property("mine", mine)
    outputs.dir(output)
    doLast {
        fun values(text: String) = Regex("(?m)^([A-Z_]+)=(.*)$").findAll(text).associate { it.groupValues[1] to it.groupValues[2].trim() }
        val values = values(mine.get())
        val constants = values(example.get()).keys.map { name ->
            val value = values[name] ?: error("$name is missing from .env. Copy .env.example to .env and fill it in.")
            "    const val $name = \"${value.replace(Regex("""[\\"$]""")) { "\\" + it.value }}\""
        }
        output.get().file("Env.kt").asFile.writeText(
            "package com.sloan.hestia\n\ninternal object Env {\n${constants.joinToString("\n")}\n}\n",
        )
    }
}

kotlin {
    android {
        namespace = "com.sloan.hestia.shared"
        compileSdk {
            version = release(37) { minorApiLevel = 1 }
        }
        minSdk = 26
        withHostTest { isIncludeAndroidResources = true }
        androidResources { enable = true }
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.configure { kotlin.srcDir(env) }
        commonMain.dependencies {
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.runtime)
            implementation(libs.compose.ui.backhandler)
            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.websockets)
            implementation(libs.lifecycle.runtime.compose)
            implementation(libs.lifecycle.viewmodel.compose)
        }
        androidMain.dependencies {
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.compose.ui.test.junit4)
            implementation(libs.compose.ui.test.manifest)
            implementation(libs.junit.vintage.engine)
            implementation(libs.kotest.assertions.core)
            implementation(libs.kotest.runner.junit5)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.okhttp.mockwebserver)
            implementation(libs.robolectric)
            implementation(libs.roborazzi)
            implementation(libs.roborazzi.compose)
        }
    }
}

compose.resources { packageOfResClass = "com.sloan.hestia.resources" }

tasks.withType<Test>().configureEach { useJUnitPlatform() }

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

/** Allows plain HTTP to the servers in `.env` and nowhere else. */
abstract class NetworkSecurity : DefaultTask() {
    @get:Input abstract val hosts: SetProperty<String>
    @get:OutputDirectory abstract val output: DirectoryProperty

    @TaskAction
    fun write() {
        val domains = hosts.get().sorted().joinToString("") { "<domain>$it</domain>" }
        val config = if (domains.isEmpty()) "" else "<domain-config cleartextTrafficPermitted=\"true\">$domains</domain-config>"
        output.file("xml/network_security.xml").get().asFile.apply { parentFile.mkdirs() }
            .writeText("<network-security-config>$config</network-security-config>")
    }
}

val networkSecurity by tasks.registering(NetworkSecurity::class) {
    val env = providers.fileContents(rootProject.layout.projectDirectory.file(".env")).asText.orElse("")
    hosts = env.map { text -> Regex("(?m)^\\w+_URL=http://([^:/\\s]+)").findAll(text).map { it.groupValues[1] }.toSet() }
}

androidComponents.onVariants { it.sources.res?.addGeneratedSourceDirectory(networkSecurity, NetworkSecurity::output) }

android {
    namespace = "com.sloan.hestia"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        applicationId = "com.sloan.hestia"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // The debug key lets it install over a debug build and keep the sign-ins.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.runtime)
}

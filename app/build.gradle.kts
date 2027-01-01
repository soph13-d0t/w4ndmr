import com.android.build.gradle.internal.lint.AndroidLintAnalysisTask
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

val versionCodeOverride = project.providers.gradleProperty("versionCode").orNull?.toIntOrNull()
val versionNameOverride = project.providers.gradleProperty("versionName").orNull

android {
    namespace = "com.w4ndmr.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.w4ndmr.app"
        minSdk = 26
        targetSdk = 34
        versionCode = versionCodeOverride ?: 8
        versionName = versionNameOverride ?: "0.0.8"

        // arm64-v8a is the only supported ABI.
        ndk {
            abiFilters += "arm64-v8a"
        }
        vectorDrawables { useSupportLibrary = true }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
    splits {
        abi { isEnable = false }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20261213")
}

// Lint resolves its tool classpath through a detached configuration, which is
// not covered by the project's resolution strategy.
gradle.taskGraph.whenReady {
    tasks.withType<AndroidLintAnalysisTask>().filter { hasTask(it) }.forEach { task ->
        task.lintTool.classpath.from.filterIsInstance<Configuration>().forEach { config ->
            config.resolutionStrategy.eachDependency {
                when (requested.group) {
                    "io.netty" -> useVersion("4.1.142.Final")
                    "org.bouncycastle" -> useVersion("1.87")
                    "com.google.guava" -> if (requested.name == "guava") useVersion("33.8.0-jre")
                    "org.apache.commons" -> if (requested.name == "commons-compress") useVersion("1.28.0")
                    "org.jdom" -> if (requested.name == "jdom2") useVersion("2.0.6.1")
                    "org.bitbucket.b_c" -> if (requested.name == "jose4j") useVersion("0.9.7")
                    "io.opentelemetry" -> if (requested.name == "opentelemetry-api") useVersion("1.69.1")
                    "com.google.protobuf" -> useVersion("3.25.5")
                    "org.apache.httpcomponents" -> when (requested.name) {
                        "httpclient" -> useVersion("4.5.14")
                        "httpcore" -> useVersion("4.4.16")
                        else -> {}
                    }
                }
            }
        }
    }
}

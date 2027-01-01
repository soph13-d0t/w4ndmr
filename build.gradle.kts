buildscript {
    configurations.classpath {
        resolutionStrategy.eachDependency {
            when (requested.group) {
                "io.netty" -> useVersion("4.1.142.Final")
                "org.bouncycastle" -> useVersion("1.87")
                "com.google.guava" -> if (requested.name == "guava") useVersion("33.8.0-jre")
                "org.apache.commons" -> if (requested.name == "commons-compress") useVersion("1.28.0")
                "org.jdom" -> if (requested.name == "jdom2") useVersion("2.0.6.1")
                "org.bitbucket.b_c" -> if (requested.name == "jose4j") useVersion("0.9.7")
                "io.opentelemetry" -> if (requested.name == "opentelemetry-api") useVersion("1.69.1")
                "com.google.protobuf" -> useVersion("3.25.5")
                "org.jetbrains.kotlin" -> if (requested.name == "kotlin-gradle-plugin") useVersion("2.5.0")
                "org.apache.httpcomponents" -> when (requested.name) {
                    "httpclient" -> useVersion("4.5.14")
                    "httpcore" -> useVersion("4.4.16")
                    else -> {}
                }
            }
        }
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}

subprojects {
    configurations.all {
        resolutionStrategy.eachDependency {
            when (requested.group) {
                "io.netty" -> useVersion("4.1.142.Final")
                "org.bouncycastle" -> useVersion("1.87")
                "com.google.guava" -> if (requested.name == "guava") useVersion("33.8.0-jre")
                "org.apache.commons" -> if (requested.name == "commons-compress") useVersion("1.28.0")
                "org.jdom" -> if (requested.name == "jdom2") useVersion("2.0.6.1")
                "org.bitbucket.b_c" -> if (requested.name == "jose4j") useVersion("0.9.7")
                "io.opentelemetry" -> if (requested.name == "opentelemetry-api") useVersion("1.69.1")
                "com.google.protobuf" -> useVersion("3.25.5")
                "org.jetbrains.kotlin" -> if (requested.name == "kotlin-gradle-plugin") useVersion("2.5.0")
                "org.apache.httpcomponents" -> when (requested.name) {
                    "httpclient" -> useVersion("4.5.14")
                    "httpcore" -> useVersion("4.4.16")
                    else -> {}
                }
            }
        }
    }
}

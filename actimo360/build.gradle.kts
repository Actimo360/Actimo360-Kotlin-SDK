plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.maven.publish)
}

android {
    namespace = "io.github.actimo360"
    resourcePrefix = "actimo360_"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true
            enableAndroidTestCoverage = true
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            test.extensions.configure<JacocoTaskExtension> {
                isIncludeNoLocationClasses = true
                excludes = listOf("jdk.internal.*")
            }
        }
    }
}

kotlin {
    explicitApi()
}

dependencies {
    implementation(libs.androidx.activity)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.webkit)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)

    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.mockwebserver)
}

mavenPublishing {
    publishToMavenCentral(automaticRelease = true)
    signAllPublications()
    coordinates(
        groupId = "io.github.Actimo360",
        artifactId = "actimo360",
        version = project.findProperty("releaseVersion")?.toString() ?: "1.0.0"
    )

    pom {
        name = "Actimo360"
        description = "The official Actimo360 SDK for Android."
        url = "https://github.com/Actimo360/Actimo360-Kotlin-SDK"
        licenses {
            license {
                name = "Apache License, Version 2.0"
                url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
            }
        }
        developers {
            developer {
                id = "actimo360"
                name = "Actimo360"
                url = "https://github.com/Actimo360"
            }
        }
        scm {
            url = "https://github.com/Actimo360/Actimo360-Kotlin-SDK"
            connection = "scm:git:https://github.com/Actimo360/Actimo360-Kotlin-SDK.git"
            developerConnection = "scm:git:ssh://git@github.com/Actimo360/Actimo360-Kotlin-SDK.git"
        }
    }
}

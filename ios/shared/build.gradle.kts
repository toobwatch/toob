plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
    kotlin("plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    jvm("desktop")
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation("org.jetbrains.compose.ui:ui-backhandler:1.9.3")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
            implementation("io.ktor:ktor-client-core:3.3.1")
            implementation("io.coil-kt.coil3:coil-compose:3.3.0")
            implementation("io.coil-kt.coil3:coil-network-ktor3:3.3.0")
        }
        iosMain.dependencies {
            implementation("io.ktor:ktor-client-darwin:3.3.1")
        }
        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation("io.ktor:ktor-client-java:3.3.1")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
            }
        }
    }
}

compose.resources {
    packageOfResClass = "watch.toob.ios.res"
}

compose.desktop {
    application {
        mainClass = "watch.toob.ios.PreviewKt"
    }
}

tasks.register<JavaExec>("dataCheck") {
    val main = kotlin.targets.getByName("desktop").compilations.getByName("main")
    dependsOn(main.compileTaskProvider)
    classpath(main.output.allOutputs, main.runtimeDependencyFiles)
    mainClass.set("watch.toob.ios.DataCheck")
    jvmArgs("-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8")
}

tasks.register<JavaExec>("preview") {
    val main = kotlin.targets.getByName("desktop").compilations.getByName("main")
    dependsOn(main.compileTaskProvider, "desktopProcessResources")
    classpath(main.output.allOutputs, main.runtimeDependencyFiles)
    mainClass.set("watch.toob.ios.PreviewKt")
    jvmArgs("-Dfile.encoding=UTF-8")
    args((project.findProperty("steps") as String? ?: "").split(',').filter { it.isNotBlank() })
}

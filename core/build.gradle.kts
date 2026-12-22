plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
    id("org.jetbrains.kotlinx.kover")
}

kotlin {
    jvmToolchain(17)
    jvm()
    js {
        nodejs()
    }
    sourceSets {
        commonMain.dependencies {
            api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

// Measures the reader on a public set of real players. The data is not part of this repository.
tasks.register<JavaExec>("readPeople") {
    group = "verification"
    val tests = kotlin.jvm().compilations["test"]
    dependsOn(tests.compileTaskProvider)
    classpath = files(tests.output.allOutputs, tests.runtimeDependencyFiles)
    mainClass = "offscript.core.PeopleKt"
}

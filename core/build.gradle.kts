plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
    id("org.jetbrains.kotlinx.kover")
}

kotlin {
    jvmToolchain(17)
    jvm()
    js {
        nodejs {
            // The property tests play thousands of runs, and a build server is slower than a desk.
            testTask { useMocha { timeout = "60s" } }
        }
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

kover {
    reports {
        total {
            log {
                groupBy = kotlinx.kover.gradle.plugin.dsl.GroupingEntityType.APPLICATION
                coverageUnits = kotlinx.kover.gradle.plugin.dsl.CoverageUnit.BRANCH
                format = "core branch coverage: <value>%"
            }
        }
        verify {
            rule("The rules of the game stay covered") {
                minBound(95)
                minBound(85, kotlinx.kover.gradle.plugin.dsl.CoverageUnit.BRANCH)
            }
        }
    }
}

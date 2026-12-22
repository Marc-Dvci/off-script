plugins {
    base
    kotlin("multiplatform") version "2.5.0" apply false
    kotlin("jvm") version "2.5.0" apply false
    kotlin("plugin.serialization") version "2.5.0" apply false
    id("org.jetbrains.kotlinx.kover") version "0.9.11" apply false
}

allprojects {
    group = "offscript"
    version = "1.0.0"
}

repositories {
    mavenCentral()
}

val ktlint: Configuration = configurations.create("ktlint")

dependencies {
    ktlint("com.pinterest.ktlint:ktlint-cli:1.8.0") {
        attributes { attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL)) }
    }
}

fun registerKtlint(name: String, about: String, vararg extra: String) = tasks.register<JavaExec>(name) {
    group = "verification"
    description = about
    classpath = ktlint
    mainClass = "com.pinterest.ktlint.Main"
    jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED")
    args(*extra, "--relative", "**/src/**/*.kt", "**/*.kts", "!**/build/**", "!**/node_modules/**")
}

val lint = registerKtlint("lint", "Checks the style of every Kotlin file.")
registerKtlint("format", "Rewrites every Kotlin file in the project's style.", "--format")

tasks.named("check") { dependsOn(lint) }

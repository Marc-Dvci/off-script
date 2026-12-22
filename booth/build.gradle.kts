plugins {
    kotlin("jvm")
    application
}

kotlin {
    jvmToolchain(17)
}

val web: Configuration by configurations.creating { isCanBeConsumed = false }

dependencies {
    implementation(project(":core"))
    web(project(mapOf("path" to ":stage", "configuration" to "web")))
    testImplementation(kotlin("test"))
}

application {
    mainClass = "offscript.booth.MainKt"
}

tasks.processResources {
    from(web) { into("web") }
}

tasks.test {
    useJUnitPlatform()
}

/** Everything in one file: java -jar off-script-booth.jar */
val boothJar = tasks.register<Jar>("boothJar") {
    group = "distribution"
    archiveFileName = "off-script-booth.jar"
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest { attributes("Main-Class" to "offscript.booth.MainKt") }
    from(sourceSets.main.get().output)
    val libraries = configurations.runtimeClasspath
    dependsOn(libraries)
    from({ libraries.get().filter { it.name.endsWith("jar") }.map { zipTree(it) } })
    exclude("META-INF/*.SF", "META-INF/versions/**/module-info.class", "module-info.class")
}

/** A folder with a program that starts by double click and brings its own Java. */
tasks.register<Exec>("boothApp") {
    group = "distribution"
    dependsOn(boothJar)
    val home = javaToolchains.launcherFor(java.toolchain).map { it.metadata.installationPath }
    val out = layout.buildDirectory.dir("app")
    val input = layout.buildDirectory.dir("libs")
    doFirst { out.get().asFile.deleteRecursively() }
    commandLine(
        home.get().file("bin/jpackage").asFile.path, "--type", "app-image", "--name", "Off Script Booth",
        "--input", input.get().asFile.path, "--main-jar", "off-script-booth.jar", "--main-class", "offscript.booth.MainKt",
        "--dest", out.get().asFile.path, "--win-console".takeIf { System.getProperty("os.name").startsWith("Windows") } ?: "--verbose",
    )
}

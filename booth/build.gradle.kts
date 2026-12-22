plugins {
    kotlin("jvm")
    application
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core"))
    testImplementation(kotlin("test"))
}

application {
    mainClass = "offscript.booth.MainKt"
}

tasks.test {
    useJUnitPlatform()
}

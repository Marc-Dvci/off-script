import java.security.MessageDigest

plugins {
    kotlin("multiplatform")
}

kotlin {
    js {
        browser {
            commonWebpackConfig {
                outputFileName = "off-script.js"
                sourceMaps = false
            }
            testTask { enabled = false }
        }
        binaries.executable()
    }
    sourceSets {
        jsMain.dependencies {
            implementation(project(":core"))
        }
    }
}

/** Writes the list of files that the service worker keeps for offline use, and stamps the worker with their version. */
abstract class ListFiles : DefaultTask() {
    @get:Internal
    abstract val folder: DirectoryProperty

    @TaskAction
    fun list() {
        val root = folder.get().asFile
        if (!root.exists()) return
        val files = root.walkTopDown().filter { it.isFile && it.name !in setOf("files.json", "sw.js") && it.extension !in setOf("map") }.sortedBy { it.path }.toList()
        val digest = MessageDigest.getInstance("SHA-256")
        files.forEach { digest.update(it.readBytes()) }
        val version = digest.digest().take(6).joinToString("") { "%02x".format(it) }
        val names = listOf("./") + files.map { it.relativeTo(root).invariantSeparatorsPath }
        root.resolve("files.json").writeText(names.joinToString(",\n  ", "[\n  ", "\n]\n") { "\"$it\"" })
        val worker = root.resolve("sw.js")
        worker.writeText(worker.readText().replace(Regex("off-script [@\\w]+"), "off-script $version"))
    }
}

for (kind in listOf("Development", "")) {
    val path = if (kind.isEmpty()) "dist/js/productionExecutable" else "dist/js/developmentExecutable"
    val list = tasks.register<ListFiles>("list${kind}Files") { folder = layout.buildDirectory.dir(path) }
    tasks.matching { it.name == "jsBrowser${kind}${if (kind.isEmpty()) "" else "Executable"}Distribution" }.configureEach { finalizedBy(list) }
}

/** The finished web files, for the booth server to carry. */
val web: Configuration by configurations.creating { isCanBeResolved = false }

artifacts {
    add(web.name, layout.buildDirectory.dir("dist/js/productionExecutable")) {
        builtBy("jsBrowserDistribution", "listFiles")
    }
}

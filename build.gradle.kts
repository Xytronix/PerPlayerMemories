plugins {
    base
    id("com.xytronix.perplayermemories.build.java") apply false
}

val modGroup = project.property("mod_group") as String
val modVersion = project.property("mod_version") as String
val hytaleServerVersion = project.property("hytale_server_range") as String

allprojects {
    group = modGroup
    version = modVersion
}

tasks {
    val singleJarManifest = register<Copy>("singleJarManifest") {
        inputs.property("modVersion", modVersion)
        inputs.property("hytaleVersion", hytaleServerVersion)
        from("bundle") {
            include("manifest.json")
        }
        into(layout.buildDirectory.dir("singlejar"))
        expand(
            "modVersion" to modVersion,
            "hytaleVersion" to hytaleServerVersion
        )
    }

    val singleJar = register<Jar>("singleJar") {
        val earlyShadow = project(":early").tasks.named<Jar>("shadowJar")
        val pluginShadow = project(":plugin").tasks.named<Jar>("shadowJar")
        dependsOn(singleJarManifest, earlyShadow, pluginShadow)
        archiveFileName.set("PerPlayerMemories-${version}.jar")
        destinationDirectory.set(layout.buildDirectory.dir("libs"))
        from(layout.buildDirectory.dir("singlejar")) {
            include("manifest.json")
        }
        from(earlyShadow.flatMap { it.archiveFile }.map { zipTree(it) }) {
            exclude("manifest.json", "META-INF/MANIFEST.MF")
        }
        from(pluginShadow.flatMap { it.archiveFile }.map { zipTree(it) }) {
            exclude("manifest.json", "META-INF/MANIFEST.MF")
        }
        from(rootProject.file("LICENSE")) {
            into("META-INF")
        }
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
        manifest.attributes(
            "Hytale-Release" to libs.hytale.asProvider().get().versionConstraint.requiredVersion,
            "Hytale-Pre-Release" to libs.hytale.pre.get().versionConstraint.requiredVersion
        )
        from("bundle/fingerprints.json") {
            into("META-INF/hyinit")
        }
        doLast {
            java.util.jar.JarFile(archiveFile.get().asFile).use { jar ->
                fun json(path: String) = jar.getInputStream(requireNotNull(jar.getJarEntry(path)) { "Missing $path" })
                    .use { groovy.json.JsonSlurper().parse(it) as Map<*, *> }
                val declared = (json("manifest.json")["Mixins"] as List<*>).flatMap { path ->
                    val config = json(path.toString())
                    listOf("mixins", "server").flatMap { key ->
                        (config[key] as? List<*>).orEmpty().map { "${config["package"]}.$it" }
                    }
                }.toSet()
                val servers = json("META-INF/hyinit/fingerprints.json")["servers"] as Map<*, *>
                val recorded = servers.values.flatMap { server ->
                    ((server as Map<*, *>)["mixins"] as Map<*, *>).keys.map { it.toString() }
                }.toSet()
                check(declared.isNotEmpty() && declared == recorded) {
                    "Update reviewed Hyinit fingerprints. Uncovered: ${declared - recorded}, stale: ${recorded - declared}"
                }
            }
        }
    }

    assemble {
        dependsOn(singleJar)
    }
}

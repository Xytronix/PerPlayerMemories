plugins {
    base
    id("com.xytronix.perplayermemories.build.java") apply false
}

val modGroup = project.property("mod_group") as String
val modVersion = project.property("mod_version") as String
val releaseVersion = libs.hytale.asProvider().get().versionConstraint.requiredVersion
val preVersion = libs.hytale.pre.get().versionConstraint.requiredVersion
val hytaleServerVersion = "=$releaseVersion || =$preVersion"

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
        manifest.attributes("Hytale-Release" to releaseVersion, "Hytale-Pre-Release" to preVersion)
        val hyinitJar = providers.gradleProperty("hyinitJar")
        val launcher = project(":early").extensions.getByType<JavaToolchainService>()
            .launcherFor { languageVersion.set(JavaLanguageVersion.of(25)) }
        val servers = listOf(releaseVersion to "fingerprintServer", preVersion to "fingerprintServerPre").map { (version, name) ->
            version to project(":early").configurations.named(name)
        }
        inputs.files(hyinitJar.map { listOf(it) }.orElse(listOf()))
        servers.forEach { (_, server) -> inputs.files(server) }
        doLast {
            check(hyinitJar.isPresent) { "Set -PhyinitJar=<path to Hyinit.jar> to record Mixin fingerprints" }
            val command = mutableListOf(launcher.get().executablePath.asFile.path, "-jar", hyinitJar.get(),
                "--write-fingerprints", archiveFile.get().asFile.path)
            servers.forEach { (expected, server) ->
                val jar = server.get().singleFile
                val actual = java.util.jar.JarFile(jar).use { it.manifest.mainAttributes.getValue("Implementation-Version") }
                check(actual == expected) { "Expected Hytale $expected, found $actual in $jar" }
                command += "--fingerprint-server=$actual=$jar"
            }
            providers.exec { commandLine(command) }.result.get()
        }
    }

    assemble {
        dependsOn(singleJar)
    }
}

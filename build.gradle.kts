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
        val hyinitJar = providers.gradleProperty("hyinitJar")
        val javaLauncher = project(":early").extensions.getByType<JavaToolchainService>()
            .launcherFor { languageVersion.set(JavaLanguageVersion.of(25)) }
        val versions = versionCatalogs.named("libs")
        val servers = listOf("hytale" to "fingerprintServer", "hytale-pre" to "fingerprintServerPre").map { (alias, name) ->
            versions.findVersion(alias).get().requiredVersion to project(":early").configurations.named(name)
        }
        inputs.files(hyinitJar.map { listOf(it) }.orElse(listOf()))
        if (hyinitJar.isPresent) servers.forEach { (_, server) -> inputs.files(server) }
        doLast {
            if (!hyinitJar.isPresent) return@doLast
            val command = mutableListOf(
                javaLauncher.get().executablePath.asFile.path,
                "-jar",
                hyinitJar.get(),
                "--write-fingerprints",
                archiveFile.get().asFile.path)
            servers.forEach { (version, server) -> command += "--fingerprint-server=$version=${server.get().singleFile}" }
            providers.exec { commandLine(command) }.result.get()
        }
    }

    assemble {
        dependsOn(singleJar)
    }
}

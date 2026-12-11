plugins {
    id("com.xytronix.perplayermemories.build.java")
}

dependencies {
    compileOnly(project(":early"))
}

base {
    archivesName.set("perplayermemories-plugin")
}

val hytalePre = extra["hytalePre"]!!

val sharedPre: SourceSet by sourceSets.creating {
    java.setSrcDirs(sourceSets.main.get().java.srcDirs)
}

dependencies {
    sharedPre.compileOnlyConfigurationName(hytalePre)
    sharedPre.compileOnlyConfigurationName(project(":early"))
}

tasks.named<JavaCompile>(sharedPre.compileJavaTaskName) {
    javaCompiler.set(javaToolchains.compilerFor { languageVersion.set(JavaLanguageVersion.of(27)) })
}

tasks.named("classes") { dependsOn(sharedPre.classesTaskName) }

tasks.withType<JavaCompile>().configureEach {
    dependsOn(":early:shadowJar")
}

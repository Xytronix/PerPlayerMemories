plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "per-player-memories"

includeBuild("build-logic")

include(
    "early",
    "plugin"
)

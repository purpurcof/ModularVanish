pluginManagement {
    repositories {
        mavenLocal()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "ModularVanish"

include("modularvanish-api")
include("modularvanish-paper")
include("modularvanish-proxy")
include("modularvanish-proxy:modularvanish-proxy-velocity")

import net.minecrell.pluginyml.bukkit.BukkitPluginDescription
import xyz.jpenilla.runpaper.task.RunServer

plugins {
    id("xyz.jpenilla.run-paper") version "3.1.0"
//    id("io.papermc.paperweight.userdev") version "1.7.2"
    id("de.eldoria.plugin-yml.paper") version "0.9.0"
}

// 1.21.11 is the oldest supported Minecraft version. Paper 26.x requires Java 25,
// while the 1.21.x line runs on its original Java 21 target.
val runMinecraftVersion = findProperty("runMinecraftVersion")?.toString() ?: "1.21.11"
val runJavaVersion = if ((runMinecraftVersion.substringBefore('.').toIntOrNull() ?: 1) >= 2) 25 else 21

dependencies {
    compileOnly(libs.paper.api)
    compileOnly(libs.folia.api)
    compileOnly(libs.placeholderapi)
    compileOnly(libs.essentialsx)
    compileOnly(libs.citizens.api)
    compileOnly(libs.squaremap.api)
    compileOnly(libs.pl3xmap.api)
    compileOnly(libs.dynmap.core.api)
    compileOnly(libs.dynmap.api)
    compileOnly(libs.miniplaceholders.api)

//    compileOnly("io.papermc.paper:paper-api:1.21.1-R0.1-SNAPSHOT")
//    paperweight.paperDevBundle("1.21.1-R0.1-SNAPSHOT")
    implementation(project(":modularvanish-api"))
    implementation(libs.kaml)
    implementation(libs.gson)
    implementation(libs.kotlinx.coroutines)
    implementation(libs.kotlin.reflect)
    implementation(libs.xseries)
    implementation(libs.commandapi.paper.shade) {
        // CommandAPI 12.1.0's shade POM references these optional modules at 12.1.0, but they are only published at 12.0.0.
        exclude(group = "dev.jorel", module = "commandapi-paper-vh")
        exclude(group = "dev.jorel", module = "commandapi-paper-mojang-mapped")
        exclude(group = "dev.jorel", module = "commandapi-paper-nms-dependency")
    }
    implementation(libs.mccoroutines.bukkit.api)
    implementation(libs.mccoroutines.bukkit.core)
    implementation(libs.mccoroutines.folia.api)
    implementation(libs.mccoroutines.folia.core)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.paper.api)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}

configurations.configureEach {
    resolutionStrategy.capabilitiesResolution.withCapability("org.bukkit:bukkit") {
        val foliaApi = libs.folia.api.get()
        select("${foliaApi.module}:${foliaApi.version}")
        because("Folia API is a superset of the Paper and Spigot APIs")
    }
    resolutionStrategy.capabilitiesResolution.withCapability("org.spigotmc:spigot-api") {
        val foliaApi = libs.folia.api.get()
        select("${foliaApi.module}:${foliaApi.version}")
        because("Folia API is a superset of the Paper and Spigot APIs")
    }
}

tasks.withType(xyz.jpenilla.runtask.task.AbstractRun::class) {
    javaLauncher = javaToolchains.launcherFor {
        // Any installed JDK of the required version is fine for local smoke runs.
        languageVersion = JavaLanguageVersion.of(runJavaVersion)
    }
    jvmArgs(/*"-XX:+AllowEnhancedClassRedefinition", */"-Dnet.kyori.adventure.text.warnWhenLegacyFormattingDetected=false")
}

tasks {
    jar {
        manifest {
            attributes["paperweight-mappings-namespace"] = "mojang"
        }
    }

    shadowJar {
        manifest {
            attributes["paperweight-mappings-namespace"] = "mojang"
        }
    }

    java {
        if (gradle.startParameter.taskNames.isNotEmpty() && (gradle.startParameter.taskNames.contains("runServer") || gradle.startParameter.taskNames.contains("runFolia"))) {
            toolchain.languageVersion = JavaLanguageVersion.of(runJavaVersion)
        }
    }

    runServer {
        runDirectory = file("run/paper-1")
        jvmArgs("-Dnet.kyori.adventure.text.warnWhenLegacyFormattingDetected=false", "-Dserver.id=lobby-1")
    }
    withType(RunServer::class.java) {
        minecraftVersion(runMinecraftVersion)
        pluginJars(shadowJar)

        downloadPlugins {
            hangar("ViaVersion", "5.6.1-SNAPSHOT+877")
            hangar("PlaceholderAPI", "2.12.3")
            modrinth("essentialsx", "2.22.0")
            modrinth("luckperms", "v5.5.17-bukkit")
            modrinth("tab-bridge", "6.2.1")
//            url("https://github.com/NEZNAMY/TAB/releases/download/5.4.0/TAB.v5.4.0.jar")
        }
        jvmArgs("-Dnet.kyori.adventure.text.warnWhenLegacyFormattingDetected=false")
    }
    register<RunServer>("runServer2") {
        description = "Runs a second Paper server for multi-server testing."
        runDirectory = file("run/paper-2")
        jvmArgs("-Dnet.kyori.adventure.text.warnWhenLegacyFormattingDetected=false", "-Dserver.id=lobby-2")
    }

    runPaper {
        folia.registerTask()
    }

//    paperweight.reobfArtifactConfiguration = io.papermc.paperweight.userdev.ReobfArtifactConfiguration.MOJANG_PRODUCTION
}

paper {
    name = rootProject.name
    version = rootProject.version as String
    description = rootProject.description
    website = findProperty("website")!! as String
    author = findProperty("author")!! as String
    defaultPermission = BukkitPluginDescription.Permission.Default.FALSE

    main = "${rootProject.group}.${findProperty("slug")!! as String}.paper.${rootProject.name}Plugin"

    foliaSupported = true

    apiVersion = "1.21.11"

    permissions {
        register("modularvanish.action.vanish.onjoin") {
            default = BukkitPluginDescription.Permission.Default.FALSE
        }
        register("modularvanish.feature.disable.*") {
            default = BukkitPluginDescription.Permission.Default.FALSE
        }
    }

    serverDependencies {
        register("Essentials") {
            required = false
        }
        register("squaremap") {
            required = false
        }
        register("LuckPerms") {
            required = false
        }
        register("PlaceholderAPI") {
            required = false
        }
        register("MiniPlaceholders") {
            required = false
        }
        register("Citizens") {
            required = false
        }
        register("TAB") {
            required = false
        }
    }
}

modrinth {
    loaders.set(listOf(
        "paper",
        "purpur",
        "folia"
    ))
}

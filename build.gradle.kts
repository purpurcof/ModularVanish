import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import com.diffplug.gradle.spotless.SpotlessExtension
import io.papermc.hangarpublishplugin.model.Platforms
import net.kyori.indra.licenser.spotless.IndraSpotlessLicenserExtension
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

plugins {
    java
    `maven-publish`
    kotlin("jvm") version "2.5.0"
    kotlin("plugin.serialization") version "2.5.0"
    id("com.gradleup.shadow") version "9.6.1"
    id("io.papermc.hangar-publish-plugin") version "0.1.4"
    id("com.modrinth.minotaur") version "2.10.0"
    id("net.kyori.indra.licenser.spotless") version "4.1.0" apply false
}

val slug = findProperty("slug") as String
description = findProperty("description") as String

fun executeGitCommand(vararg command: String): String {
    val processBuilder = ProcessBuilder("git", *command)
    val process = processBuilder.start()
    val byteOut = ByteArrayOutputStream()
    process.inputStream.copyTo(byteOut)
    process.waitFor()
    return byteOut.toString(Charsets.UTF_8).trim()
}

fun lastCommitMessages(): String {
    val url = URL("https://api.github.com/repos/purpurcof/$name/actions/runs?status=success&per_page=1")
    val connection = url.openConnection() as HttpURLConnection
    connection.requestMethod = "GET"
    connection.setRequestProperty("Accept", "application/vnd.github.v3+json")
    // TODO: fix this
    /*val response = runCatching { connection.inputStream.bufferedReader().use { it.readText() } }.getOrNull() ?: let {
        println("Failed to fetch last commit messages from GitHub Actions API: ${connection.responseCode} ${connection.responseMessage}")
        return "No recent commits found."
    }

    val sha = JsonParser.parseString(response).asJsonObject.getAsJsonArray("workflow_runs").let {
        if (it.size() == 0) {
            null
        } else {
            it.get(0).asJsonObject.get("head_sha").asString
        }
    }

    return if (sha != null) {
        executeGitCommand("log", "--pretty=format:%C(auto)%h %s %C(blue)<%an>", "$sha..HEAD")
    } else {
        "No changes"
    }*/
    return "Changelog unavailable due to API changes."
}

fun lastReleaseCommitMessages(): String {
    val url = URL("https://api.github.com/repos/purpurcof/$name/releases")
    val connection = url.openConnection() as HttpURLConnection
    connection.requestMethod = "GET"
    connection.setRequestProperty("Accept", "application/vnd.github.v3+json")
    val response = connection.inputStream.bufferedReader().use { it.readText() }
    // TODO: fix this
    /*val previousReleaseVersion = JsonParser.parseString(response).asJsonArray.get(1).asJsonObject.get("tag_name").asString

    val currentProjectVersion = versionString

    return executeGitCommand("log", "--pretty=format:%s%n", "$previousReleaseVersion..$currentProjectVersion")*/

    return "Changelog unavailable due to API changes."
}

val versionString: String = findProperty("version")!! as String
val isRelease: Boolean = (System.getenv("HANGAR_BUILD_CHANNEL") ?: "Snapshot") == "Release"

val publishVersion = if (isRelease) versionString else "$versionString-build.${System.getenv("GITHUB_RUN_NUMBER") ?: "dev"}"
val commitVersion = publishVersion + "-" + (System.getenv("GITHUB_SHA")?.substring(0, 7) ?: "local")
version = commitVersion

val changelogContent: String = if (isRelease) lastReleaseCommitMessages() else lastCommitMessages()

/*
tasks {
    publishAllPublicationsToHangar {
        this.dependsOn(shadowJar)
        this.mustRunAfter(shadowJar)
    }
}
*/

allprojects {
    group = findProperty("group")!! as String
    version = findProperty("version")!! as String

    plugins.apply("java")
    plugins.apply("org.jetbrains.kotlin.jvm")
    plugins.apply("org.jetbrains.kotlin.plugin.serialization")
    plugins.apply("maven-publish")
    plugins.apply("com.gradleup.shadow")
    plugins.apply("java-library")
    plugins.apply("com.modrinth.minotaur")
    if (path.startsWith(":modularvanish")) {
        plugins.apply("net.kyori.indra.licenser.spotless")

        extensions.configure<IndraSpotlessLicenserExtension>("indraSpotlessLicenser") {
            licenseHeaderFile(rootProject.file("license_header.txt"))
            property("name", rootProject.name)
            property("url", "https://github.com/purpurcof/ModularVanish")
        }

        extensions.configure<SpotlessExtension>("spotless") {
            // Exclusions are rooted at src: a leading **/ makes Gradle scan the whole project directory.
            java {
                target("src/**/*.java")
                targetExclude("src/**/generated/**", "src/**/build/**", "src/**/docs/**")
            }
            kotlin {
                target("src/**/*.kt")
                targetExclude("src/**/generated/**", "src/**/build/**", "src/**/docs/**")
                ktlint(libs.versions.ktlint.get())
            }
            groovy {
                target("src/**/*.groovy")
                targetExclude("src/**/generated/**", "src/**/build/**", "src/**/docs/**")
            }
        }

        pluginManager.withPlugin("com.diffplug.spotless") {
            tasks.named("build") {
                dependsOn("spotlessApply")
            }
        }
    }

    repositories {
        mavenLocal()
        mavenCentral()

        maven {
            name = "upstream-snapshots"
            url = uri("https://repo.sayandev.org/snapshots")
        }

        maven {
            name = "upstream-releases"
            url = uri("https://repo.sayandev.org/releases")
        }

        maven {
            name = "velocitab"
            url = uri("https://repo.william278.net/releases")
        }

        maven {
            name = "jitpack"
            url = uri("https://jitpack.io")
        }

        maven {
            name = "codemc"
            url = uri("https://repo.codemc.org/repository/maven-public/")
        }

        maven {
            name = "papermc"
            url = uri("https://repo.papermc.io/repository/maven-public/")
        }

        maven {
            name = "extendedclip"
            url = uri("https://repo.extendedclip.com/content/repositories/placeholderapi/")
        }

        maven {
            name = "citizens"
            url = uri("https://repo.citizensnpcs.co/")
        }

        maven {
            name = "essentialsx"
            url = uri("https://repo.essentialsx.net/releases/")
        }

        maven {
            name = "snatype-snapshots"
            url = uri("https://oss.sonatype.org/content/repositories/snapshots")
        }

        maven {
            name = "codeberg"
            url = uri("https://codeberg.org/api/packages/Andre601/maven/")
        }

        maven {
            name = "scarsz"
            url = uri("https://nexus.scarsz.me/content/groups/public/")
        }

        maven {
            name = "modrinth-repo"
            url = uri("https://api.modrinth.com/maven/")
        }

        maven {
            name = "dynmap"
            url = uri("https://repo.mikeprimm.com/")
        }
    }

    tasks {
        processResources {
            filesMatching(listOf("**plugin.yml", "**plugin.json")) {
                expand(
                    "version" to commitVersion,
                    "slug" to slug,
                    "name" to rootProject.name,
                    "description" to rootProject.description.toString()
                )
            }
        }
    }

    /*
    modrinth {
        val modrinthApiKey = System.getenv("MODRINTH_API_TOKEN") ?: (project.findProperty("modrinth.api.token") as? String)
        val modrinthChangelog = if (System.getenv("MODRINTH_CHANGELOG").isNullOrEmpty()) changelogContent else System.getenv("MODRINTH_CHANGELOG")

        token.set(modrinthApiKey)
        projectId.set("${rootProject.property("modrinthProjectID")}")

        versionNumber.set(if (isRelease) versionString else publishVersion.replace("-build.", "-b").replace("-SNAPSHOT", ""))
        versionType.set(System.getenv("MODRINTH_BUILD_CHANNEL") ?: "beta")
        uploadFile.set(tasks.shadowJar.flatMap { it.archiveFile })
        gameVersions.set("${rootProject.property("modrinthMinecraftVersions")}".split(","))
        failSilently.set(true)
        detectLoaders.set(true)

        changelog.set(modrinthChangelog)

        syncBodyFrom.set(rootProject.file("README.md").readText())
    }
    */
}

subprojects {
    java {
        withSourcesJar()

        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
        disableAutoTargetJvm()
    }

    tasks {
        withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
            compilerOptions {
                jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
            }
        }

        jar {
            archiveClassifier.set("unshaded")
        }

        build {
            dependsOn(shadowJar)
        }

        withType<ShadowJar> {
            archiveFileName.set("${rootProject.name}-${commitVersion}-${this@subprojects.name.removePrefix("modularvanish-")}.jar")
            archiveClassifier.set(null as String?)
            destinationDirectory.set(file(rootProject.projectDir.path + "/bin"))
            from("LICENSE")

            mergeServiceFiles()

            // Do not ship signatures from shaded dependencies.
            exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
            // Multi-release jars: keep versioned classes, drop the module descriptors.
            exclude("module-info.class", "META-INF/versions/**/module-info.class")

            // Never relocate Kotlin or kotlinx; they are shared with the platform/runtime.
            // Adventure is compileOnly and therefore never present in the shaded output.
            // Gson, SLF4J and Caffeine are provided by Paper and Velocity. Relocating them
            // breaks platform interop (DataFixerUpper, Adventure), Guice injection of
            // org.slf4j.Logger, and Velocity's Caffeine-backed event service, so use the
            // platform copies instead.
            exclude("com/google/gson/**", "org/slf4j/**", "com/github/benmanes/caffeine/**")
            // JDBC drivers are intentionally not relocated: they are loaded by their
            // original class names from SQLDatabase and rely on bundled native resources.
            relocate("com.google.protobuf", "me.purpurcof.modularvanish.libs.protobuf")
            relocate("com.google.errorprone", "me.purpurcof.modularvanish.libs.errorprone")
            relocate("redis.clients", "me.purpurcof.modularvanish.libs.jedis")
            relocate("org.apache.commons.pool2", "me.purpurcof.modularvanish.libs.pool2")
            relocate("org.apache.commons.logging", "me.purpurcof.modularvanish.libs.commonslogging")
            relocate("org.json", "me.purpurcof.modularvanish.libs.json")
            relocate("dev.jorel.commandapi", "me.purpurcof.modularvanish.libs.commandapi")
            relocate("org.jetbrains.exposed", "me.purpurcof.modularvanish.libs.exposed")
            relocate("org.spongepowered", "me.purpurcof.modularvanish.libs.configurate")
            relocate("io.leangen.geantyref", "me.purpurcof.modularvanish.libs.geantyref")
            relocate("org.reflections", "me.purpurcof.modularvanish.libs.reflections")
            relocate("javassist", "me.purpurcof.modularvanish.libs.javassist")
            relocate("com.charleskorn.kaml", "me.purpurcof.modularvanish.libs.kaml")
            relocate("it.krzeminski", "me.purpurcof.modularvanish.libs.snakeyaml")
            relocate("okio", "me.purpurcof.modularvanish.libs.okio")
            relocate("net.thauvin", "me.purpurcof.modularvanish.libs.urlencoder")
            relocate("org.java_websocket", "me.purpurcof.modularvanish.libs.websocket")
            relocate("com.cryptomorin.xseries", "me.purpurcof.modularvanish.libs.xseries")
            relocate("org.checkerframework", "me.purpurcof.modularvanish.libs.checkerframework")
            relocate("com.github.shynixn.mccoroutine", "me.purpurcof.modularvanish.libs.mccoroutine")
            relocate("waffle", "me.purpurcof.modularvanish.libs.waffle")
            relocate("com.sun.jna", "me.purpurcof.modularvanish.libs.jna")
        }
    }

    publishing {
        publications {
            create<MavenPublication>("maven") {
                from(components["shadow"])
                artifact(tasks["sourcesJar"])
                this.version = versionString

                setPom(this)
            }
        }
    }
}

fun setPom(publication: MavenPublication) {
    publication.pom {
        name.set("modularvanish")
        description.set(project.description)
        url.set("https://github.com/purpurcof/ModularVanish")
        licenses {
            license {
                name.set("GNU General Public License v3.0")
                url.set("https://github.com/purpurcof/ModularVanish/blob/master/LICENSE")
            }
        }
        developers {
            developer {
                id.set("purpurcof")
                name.set("purpurcof")
            }
        }
        scm {
            connection.set("scm:git:github.com/purpurcof/ModularVanish.git")
            developerConnection.set("scm:git:ssh://github.com/purpurcof/ModularVanish.git")
            url.set("https://github.com/purpurcof/ModularVanish/tree/master")
        }
    }
}

/*
hangarPublish {
    publications.register("plugin") {
        version.set(if (isRelease) versionString else publishVersion)
        channel.set(System.getenv("HANGAR_BUILD_CHANNEL") ?: "Snapshot")
        changelog.set(if (System.getenv("HANGAR_CHANGELOG").isNullOrEmpty()) changelogContent else System.getenv("HANGAR_CHANGELOG"))
        id.set(slug)
        apiKey.set(System.getenv("HANGAR_API_TOKEN"))

        platforms {
            register(Platforms.PAPER) {
                jar.set(project(":modularvanish-paper").tasks.shadowJar.flatMap { it.archiveFile })
                platformVersions.set((property("paperVersion") as String).split(",").map { it.trim() })
            }

            register(Platforms.VELOCITY) {
                jar.set(project(":modularvanish-proxy:modularvanish-proxy-velocity").tasks.shadowJar.flatMap { it.archiveFile })
                platformVersions.set((property("velocityVersion") as String).split(",").map { it.trim() })
            }
        }
    }
}
*/

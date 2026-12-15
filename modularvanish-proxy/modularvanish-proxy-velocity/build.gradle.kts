plugins {
    id("xyz.jpenilla.run-velocity") version "3.1.0"
}

dependencies {
    compileOnly(libs.velocity.api)
    compileOnly(libs.velocitab)
    compileOnly(libs.miniplaceholders.api)

    api(project(":modularvanish-proxy"))
    implementation(libs.kaml)
    implementation(libs.kotlinx.coroutines)
    implementation(libs.commandapi.velocity.shade)
    implementation(libs.faststats.velocity)
    implementation(libs.mccoroutines.velocity.api)
    implementation(libs.mccoroutines.velocity.core)
}

tasks.withType(xyz.jpenilla.runtask.task.AbstractRun::class) {
    javaLauncher = javaToolchains.launcherFor {
        vendor = JvmVendorSpec.JETBRAINS
        languageVersion = JavaLanguageVersion.of(25)
    }
    jvmArgs("-XX:+AllowEnhancedClassRedefinition", "-Dnet.kyori.adventure.text.warnWhenLegacyFormattingDetected=false", "-Dvelocity.packet-decode-logging=true")
}


tasks {
    runVelocity {
        velocityVersion("3.5.1")

        javaLauncher =
            rootProject.javaToolchains.launcherFor {
                vendor = JvmVendorSpec.JETBRAINS
                languageVersion = JavaLanguageVersion.of(25)
            }

        downloadPlugins {
            modrinth("miniplaceholders", "3.2.0")
            modrinth("luckperms", "v5.5.17-velocity")
            modrinth("tab-was-taken", "on2YAQXR")
        }
    }
}

dependencies {
    compileOnlyApi(libs.discordsrv)
    compileOnlyApi(libs.luckperms.api)
    compileOnlyApi(libs.advancedserverlist)
    compileOnlyApi(libs.tab.api)

    // Adventure is provided by the platform at runtime.
    compileOnlyApi(libs.adventure.api)
    compileOnlyApi(libs.adventure.text.minimessage)

    api(libs.kotlinx.coroutines)
    api(libs.exposed.core)
    api(libs.exposed.jdbc)
    api(libs.exposed.dao)
    api(libs.exposed.kotlin.datetime)

    implementation(libs.kaml)
    implementation(libs.gson)
    implementation(libs.configurate.core)
    implementation(libs.reflections)
    implementation(libs.jedis)
    implementation(libs.java.websocket)
    implementation(libs.mysql.connector)
    implementation(libs.mariadb)
    implementation(libs.sqlite.jdbc)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}

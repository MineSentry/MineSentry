plugins {
    id("buildsrc.convention.common")
    id("buildsrc.convention.platform")
}

repositories {
    mavenCentral()
}

dependencies {
    compileOnly(libs.velocity.api)
    compileOnly(libs.bridger)
    // Velocity does not bundle Kotlin; shade stdlib so the plugin can load.
    shade(kotlin("stdlib"))

    implementation(libs.bstats.velocity)
    shade(libs.bstats.velocity)
}

// bStats は他プラグインとの衝突を避けるためリロケートが必須（しないと起動時に例外になる）
tasks.shadowJar {
    relocate("org.bstats", "com.minesentry.minesentry.velocity.libs.bstats")
}

kotlin {
    jvmToolchain(25)
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version,
    )
    inputs.properties(props)
    filesMatching("velocity-plugin.json") {
        expand(props)
    }
}

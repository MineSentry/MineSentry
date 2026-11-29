plugins {
    id("buildsrc.convention.common")
}

repositories {
    mavenCentral()
}

dependencies {
    compileOnly(libs.bridger)
    testImplementation(libs.bridger)
    testImplementation(kotlin("test"))
}
// 実行中のバージョンをアップデート確認で使う
tasks.processResources {
    val props = mapOf("version" to project.version.toString())
    inputs.properties(props)
    filesMatching("minesentry-build.properties") {
        expand(props)
    }
}

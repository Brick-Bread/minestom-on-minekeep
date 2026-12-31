// A Minestom server that works as custom.jar.
plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("net.minestom:minestom:2026.12.17a-26.4.1")
    implementation("org.slf4j:slf4j-api:2.0.20")
    runtimeOnly("org.slf4j:slf4j-simple:2.0.20")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

// Way 1: everything in one file. ./gradlew :starter:shadowJar
tasks.shadowJar {
    archiveFileName.set("custom.jar")
    manifest.attributes("Main-Class" to "starter.Main", "Enable-Native-Access" to "ALL-UNNAMED")
    mergeServiceFiles()
}

// Way 2: a small jar with a folder of libraries next to it. ./gradlew :starter:thin
tasks.register<Sync>("thin") {
    into(layout.buildDirectory.dir("thin"))
    from(tasks.jar) { rename { "custom.jar" } }
    into("custom-lib") { from(configurations.runtimeClasspath) }
}

tasks.jar {
    val libraries = configurations.runtimeClasspath
    inputs.files(libraries)
    manifest.attributes("Main-Class" to "starter.Main", "Enable-Native-Access" to "ALL-UNNAMED")
    doFirst { manifest.attributes("Class-Path" to libraries.get().joinToString(" ") { "custom-lib/${it.name}" }) }
}

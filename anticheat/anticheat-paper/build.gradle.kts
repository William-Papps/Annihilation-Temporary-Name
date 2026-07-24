plugins {
    `java-library`
}

dependencies {
    implementation(project(":anticheat-api"))
    implementation(project(":anticheat-common"))
    implementation(project(":anticheat-simulation"))
    implementation(project(":anticheat-checks"))
    implementation(project(":anticheat-replay"))

    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    compileOnly("com.github.retrooper:packetevents-spigot:2.13.0")
}

tasks.jar {
    archiveBaseName.set("AnnihilationAnticheat")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    dependsOn(
        ":anticheat-api:jar",
        ":anticheat-common:jar",
        ":anticheat-simulation:jar",
        ":anticheat-checks:jar",
        ":anticheat-replay:jar",
    )
    from(configurations.runtimeClasspath.map { classpath ->
        classpath.map { file -> if (file.isDirectory) file else zipTree(file) }
    })
}

val resolvedPluginVersion = project.version.toString()

tasks.processResources {
    inputs.property("version", resolvedPluginVersion)
    filesMatching("plugin.yml") {
        expand("version" to resolvedPluginVersion)
    }
}

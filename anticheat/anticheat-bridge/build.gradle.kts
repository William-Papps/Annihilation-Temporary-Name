plugins {
    `java-library`
}

dependencies {
    implementation(project(":anticheat-api"))
    implementation(project(":anticheat-common"))

    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    compileOnly("ac.grim.grimac:GrimAPI:1.2.4.0")

    testImplementation("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    testImplementation("ac.grim.grimac:GrimAPI:1.2.4.0")
}

tasks.jar {
    archiveBaseName.set("AnnihilationAnticheatBridge")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    dependsOn(
        ":anticheat-api:jar",
        ":anticheat-common:jar",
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

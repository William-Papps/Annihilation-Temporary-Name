plugins {
    base
}

allprojects {
    group = "dev.annihilation.anticheat"
    version = "0.1.0-SNAPSHOT"

    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/") {
            name = "papermc"
        }
        maven("https://repo.codemc.io/repository/maven-releases/") {
            name = "codemcReleases"
        }
        maven("https://repo.codemc.io/repository/maven-snapshots/") {
            name = "codemcSnapshots"
        }
        maven("https://repo.grim.ac/snapshots") {
            name = "grimSnapshots"
            content {
                includeGroup("ac.grim.grimac")
            }
        }
    }
}

subprojects {
    apply(plugin = "java-library")

    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion.set(JavaLanguageVersion.of(21))
        withSourcesJar()
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release.set(21)
        options.compilerArgs.addAll(listOf("-Xlint:all", "-Werror"))
    }

    dependencies {
        "testImplementation"(platform("org.junit:junit-bom:5.13.4"))
        "testImplementation"("org.junit.jupiter:junit-jupiter")
        "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        failFast = false
    }
}

tasks.named("clean") {
    dependsOn(subprojects.map { "${it.path}:clean" })
}

tasks.named("build") {
    dependsOn(subprojects.map { "${it.path}:build" })
}

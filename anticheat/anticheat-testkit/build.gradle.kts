plugins {
    `java-library`
}

dependencies {
    api(project(":anticheat-replay"))
}

tasks.register<JavaExec>("performanceProbe") {
    group = "verification"
    description = "Runs the deterministic milestone-one state/simulation microprobe."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("dev.annihilation.anticheat.testkit.PerformanceProbe")
}

tasks.register<JavaExec>("correctionPerformanceProbe") {
    group = "verification"
    description = "Measures neutral historical-reach and mining state-machine hot paths."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("dev.annihilation.anticheat.testkit.CorrectionPerformanceProbe")
}

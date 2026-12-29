
dependencies {
    implementation(project(":core"))
    compileOnly("org.spongepowered:configurate-yaml:4.2.0-GeyserMC-SNAPSHOT")
    compileOnly("net.kyori:adventure-api:4.18.0")
    compileOnly("org.geysermc.geyser:core:${property("geyser_version")}")
    compileOnly("org.geysermc.geyser:spigot:${property("geyser_version")}") { isTransitive = false }
    compileOnly("org.spigotmc:spigot-api:1.16.5-R0.1-SNAPSHOT")
    compileOnly("com.github.retrooper:packetevents-spigot:2.10.0")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testImplementation("org.geysermc.geyser:core:${property("geyser_version")}")
    testImplementation("org.mockito:mockito-core:5.14.2")
    testImplementation("com.fasterxml.jackson.core:jackson-databind:2.17.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")

}


val regionPack by tasks.registering(Zip::class) {
    from("src/region-pack")
    archiveFileName.set("GeyserPlusRegions.mcpack")
    destinationDirectory.set(layout.buildDirectory.dir("packs"))
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

tasks {
    processResources { from(regionPack) }
    test {
        useJUnitPlatform()
    }
    shadowJar {
        archiveClassifier.set("")
        archiveFileName.set("GeyserPlus-Spigot.jar")
        relocate("org.spongepowered", "dev.letsgoaway.relocate.org.spongepowered")
        relocate("io.leangen.geantyref", "dev.letsgoaway.io.leangen.geantyref")
        relocate("com.fasterxml", "dev.letsgoaway.relocate.com.fasterxml")
        relocate("net.kyori", "org.geysermc.geyser.platform.spigot.shaded.net.kyori") {
            exclude("net.kyori.adventure.text.logger.slf4j.ComponentLogger")
        }
        relocate("it.unimi.dsi.fastutil", "org.geysermc.geyser.platform.spigot.shaded.it.unimi.dsi.fastutil")
    }
}

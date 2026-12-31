dependencies {
    implementation("org.spongepowered:configurate-yaml:4.1.2")
    implementation("io.leangen.geantyref:geantyref:1.3.15")
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("org.slf4j:slf4j-api:2.0.9")

    testImplementation(project(":testing"))
    testImplementation("org.junit.jupiter:junit-jupiter-api:5.10.0")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.10.0")
    testRuntimeOnly("org.slf4j:slf4j-simple:2.0.9")
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.novaco.luxapi.commons")
    }
}

tasks.test {
    useJUnitPlatform()

    testLogging {
        events("passed", "skipped", "failed")
    }
}
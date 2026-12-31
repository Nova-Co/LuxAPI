plugins {
    kotlin("jvm")
    id("java")
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":commons"))
    implementation("com.google.code.gson:gson:2.10.1")

    implementation("com.zaxxer:HikariCP:5.1.0")

    implementation("org.xerial:sqlite-jdbc:3.45.1.0")
    implementation("com.mysql:mysql-connector-j:9.3.0")
    implementation("org.mariadb.jdbc:mariadb-java-client:3.3.3")

    compileOnly("redis.clients:jedis:8.1.0")

    // --- Unit Testing Framework ---
    testImplementation(project(":testing"))
    testImplementation("org.junit.jupiter:junit-jupiter-api:5.10.0")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.10.0")
    testImplementation("org.mockito:mockito-core:5.11.0")
    testImplementation("com.h2database:h2:2.6.260")
    testImplementation("redis.clients:jedis:8.1.0") {
        exclude(group = "com.google.code.gson")
    }
}

kotlin {
    jvmToolchain(21)
}

tasks.jar {
    manifest {
        attributes("Automatic-Module-Name" to "com.novaco.luxapi.database")
    }
}

tasks.test {
    useJUnitPlatform()

    testLogging {
        events("passed", "skipped", "failed")
    }
}
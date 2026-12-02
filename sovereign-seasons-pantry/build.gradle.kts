// Fuerza versiones sin vulnerabilidades en las dependencias transitivas del plugin Shadow.
buildscript {
    dependencies {
        constraints {
            classpath("org.apache.logging.log4j:log4j-core:2.25.5")
            classpath("org.apache.logging.log4j:log4j-api:2.25.5")
            classpath("org.codehaus.plexus:plexus-utils:4.0.3")
        }
    }
}

plugins {
    `java-library`
    id("com.gradleup.shadow") version "8.3.11"
}

group = "com.sovereignseasons"
version = "1.0.0"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    // Core relocates its own FoliaLib copy, so Pantry must shade and relocate a separate one
    implementation("com.github.TechnicallyCoded:FoliaLib:0.4.4")
    compileOnly(project(":sovereign-seasons-core"))

    testImplementation("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    testImplementation(project(":sovereign-seasons-core"))
    // Only to bootstrap Paper's registries (Material.isBlock/isItem/isAir/isSolid) so the
    // hand-rolled Proxy-based tests below don't need a real server; see
    // com.sovereignseasons.pantry.testsupport.MockBukkitBootstrapListener.
    testImplementation("org.mockbukkit.mockbukkit:mockbukkit-v1.21:4.110.0")
    testImplementation(platform("org.junit:junit-bom:5.14.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    // compile scope too: the MockBukkitBootstrapListener implements LauncherSessionListener
    testImplementation("org.junit.platform:junit-platform-launcher")
    testImplementation("org.assertj:assertj-core:3.27.7")
}

tasks {
    compileJava {
        options.encoding = "UTF-8"
        options.release.set(21)
    }

    compileTestJava {
        options.encoding = "UTF-8"
        options.release.set(21)
    }

    jar {
        // The plugin JAR is the shadow JAR; the plain JAR gets a classifier so the two never overwrite each other
        archiveClassifier.set("plain")
    }

    shadowJar {
        archiveClassifier.set("")
        relocate("com.tcoded.folialib", "com.sovereignseasons.pantry.libs.folialib")
    }

    build {
        dependsOn(shadowJar)
    }

    test {
        useJUnitPlatform()
    }

    processResources {
        filteringCharset = "UTF-8"
        filesMatching("plugin.yml") {
            expand("version" to project.version)
        }
    }
}

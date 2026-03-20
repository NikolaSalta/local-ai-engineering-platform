plugins {
    kotlin("jvm") version "2.0.21"
    kotlin("plugin.serialization") version "2.0.21"
    id("org.jetbrains.intellij") version "1.17.4"
}

// ./gradlew runIdeQuick — same as runIde but skips buildSearchableOptions (no extra traverseUI JVM)
if (gradle.startParameter.taskNames.contains("runIdeQuick")) {
    extra["localAi.skipSearchableOptions"] = "true"
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testImplementation("org.mockito:mockito-core:5.14.2")
    testImplementation("org.mockito.kotlin:mockito-kotlin:5.4.0")
}

intellij {
    version.set(providers.gradleProperty("platformVersion"))
    type.set(providers.gradleProperty("platformType"))
    plugins.set(emptyList())
}

kotlin {
    jvmToolchain(17)
}

val skipSearchableOptions: Boolean
    get() = findProperty("localAi.skipSearchableOptions")?.toString()?.equals("true", ignoreCase = true) == true

tasks {
    withType<Test> {
        useJUnitPlatform()
    }

    named("buildSearchableOptions") {
        enabled = !skipSearchableOptions
    }

    patchPluginXml {
        version.set(providers.gradleProperty("pluginVersion"))
        sinceBuild.set(providers.gradleProperty("platformSinceBuild"))
        pluginDescription.set(
            """
            Local-first IntelliJ platform for repository analysis, evidence-gated engineering workflows, and Ollama-based local model routing.
            """.trimIndent()
        )
    }

    runIde {
        jvmArgs(
            "-Xmx2048m",
            "-Dlocal.ai.dev.mode=true"
        )
    }

    register("runIdeQuick") {
        group = "intellij"
        description = "Runs the plugin sandbox like runIde but skips buildSearchableOptions (faster; use full runIde/buildPlugin when you need Settings searchable options)."
        dependsOn("runIde")
    }
}

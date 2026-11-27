import org.gradle.plugins.ide.eclipse.model.Classpath
import org.gradle.plugins.ide.eclipse.model.Container
import org.gradle.plugins.ide.eclipse.model.Library
import java.io.File

// The bounded A2A / Quarkus experiment. It depends on core only through core's
// published jar (project(":")), never on core's source tree, and core carries no
// Quarkus or A2A on its classpath. Production code MUST NOT depend on this project.
plugins {
    java
    eclipse
    id("io.quarkus") version "3.39.1"
    checkstyle
    pmd
    id("com.github.spotbugs") version "6.5.10"
    jacoco
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

val a2aVersion = "1.3.0.Final"
val quarkusVersion = "3.39.1"

sourceSets {
    main {
        java {
            setSrcDirs(listOf("src"))
        }
        resources {
            setSrcDirs(listOf("src"))
            exclude("**/*.java")
        }
    }
    test {
        java {
            setSrcDirs(listOf("tst"))
        }
        resources {
            setSrcDirs(listOf("tst"))
            exclude("**/*.java")
        }
    }
}

dependencies {
    implementation(project(":"))

    implementation(enforcedPlatform("io.quarkus.platform:quarkus-bom:$quarkusVersion"))
    implementation("org.a2aproject.sdk:a2a-java-sdk-client:$a2aVersion")
    implementation("org.a2aproject.sdk:a2a-java-sdk-client-transport-jsonrpc:$a2aVersion")
    implementation("org.a2aproject.sdk:a2a-java-sdk-reference-jsonrpc:$a2aVersion")

    testImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.register<JavaExec>("a2aRequest") {
    group = "application"
    description = "Sends one request to the experimental A2A worker."
    mainClass.set("chatmap.a2a.experiment.ExperimentClient")
    classpath = sourceSets["main"].runtimeClasspath
    workingDir = layout.projectDirectory.asFile
    args(providers.gradleProperty("request").getOrElse("complete:hello"))
}

tasks.register<JavaExec>("a2aContinue") {
    group = "application"
    description = "Runs the same-task A2A input-continuation experiment."
    mainClass.set("chatmap.a2a.experiment.ContinuationClient")
    classpath = sourceSets["main"].runtimeClasspath
    workingDir = layout.projectDirectory.asFile
    args(providers.gradleProperty("answer").getOrElse("continued hello"))
}

tasks.register<JavaExec>("a2aModelRecord") {
    group = "application"
    description = "Records one real model-backed A2A task in an isolated ChatMap ledger."
    mainClass.set("chatmap.a2a.experiment.ModelRecordingClient")
    classpath = sourceSets["main"].runtimeClasspath
    workingDir = layout.projectDirectory.asFile
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    args(providers.gradleProperty("request")
        .getOrElse("Explain durable task history in two short sentences."))
}

tasks.register<JavaExec>("a2aSemanticProbe") {
    group = "verification"
    description = "Checks one model-backed A2A response against an exact factual contract."
    mainClass.set("chatmap.a2a.experiment.SemanticProbeClient")
    classpath = sourceSets["main"].runtimeClasspath
    workingDir = layout.projectDirectory.asFile
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    if (project.hasProperty("liveLlm")) {
        systemProperty("chatmap.live.llm", project.property("liveLlm").toString())
    }
    if (project.hasProperty("liveOllamaTarget")) {
        systemProperty("chatmap.live.ollama.target", project.property("liveOllamaTarget").toString())
    }
}

// --- Eclipse without Buildship: copy all dependency jars into lib/ and have the
// --- generated .classpath reference them there, mirroring the core project.
// --- Unlike core, experiment/lib/ is generated-only (gitignored by the default
// --- `*.jar` rule), so run `./gradlew eclipse` once after checkout to populate
// --- it before opening this project in Eclipse. See the note in the root build.
val copyLibs by tasks.registering(Sync::class) {
    description = "Copies all dependency jars into lib/ for a non-Buildship Eclipse setup."
    group = "ide"
    from(configurations.compileClasspath)
    from(configurations.runtimeClasspath)
    from(configurations.testCompileClasspath)
    from(configurations.testRuntimeClasspath)
    into(layout.projectDirectory.dir("lib"))
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

eclipse {
    project {
        natures.remove("org.eclipse.buildship.core.gradleprojectnature")
        buildCommands.removeIf {
            it.name == "org.eclipse.buildship.core.gradleprojectbuilder"
        }
    }
    classpath {
        file {
            whenMerged {
                val classpath = this as Classpath
                classpath.entries.removeIf {
                    it is Container && it.path.contains("buildship")
                }
                classpath.entries
                    .filterIsInstance<Library>()
                    .forEach { lib ->
                        lib.path = "lib/" + File(lib.path).name
                        lib.sourcePath = null
                        val scope = lib.entryAttributes["gradle_used_by_scope"]?.toString()
                        if (scope.isNullOrEmpty()) {
                            lib.entryAttributes["gradle_used_by_scope"] = "test"
                        }
                    }
            }
        }
    }
}

tasks.named("eclipseClasspath") { dependsOn(copyLibs) }

tasks.named("eclipseJdt") {
    doLast {
        val prefs = layout.projectDirectory.file(".settings/org.eclipse.jdt.core.prefs").asFile
        if (prefs.isFile) {
            val cleaned = prefs.readLines()
                .dropWhile { it == "#" || it.matches(Regex("#[A-Z][A-Za-z]{2} .* \\d{4}")) }
            prefs.writeText(cleaned.joinToString(System.lineSeparator(), postfix = System.lineSeparator()))
        }
    }
}

checkstyle {
    toolVersion = "10.18.0"
    configFile = file("${rootDir}/config/checkstyle/checkstyle.xml")
    isIgnoreFailures = false
    isShowViolations = true
}

pmd {
    toolVersion = "7.26.0"
    isConsoleOutput = true
    isIgnoreFailures = false
    ruleSets = emptyList()
    ruleSetConfig = resources.text.fromFile(file("${rootDir}/config/pmd/pmd.xml"))
}

spotbugs {
    toolVersion = "4.10.3"
    ignoreFailures.set(false)
    excludeFilter.set(file("${rootDir}/config/spotbugs/exclude.xml"))
}

jacoco {
    toolVersion = "0.8.15"
}

tasks.named<Test>("test") {
    finalizedBy(tasks.named("jacocoTestReport"))
}

tasks.named<JacocoReport>("jacocoTestReport") {
    dependsOn(tasks.named("test"))
    reports {
        xml.required.set(true)
        html.required.set(true)
        html.outputLocation.set(layout.buildDirectory.dir("reports/jacoco/html"))
    }
}

tasks.named("check") {
    dependsOn(
        tasks.named("checkstyleMain"),
        tasks.named("pmdMain"),
        tasks.named("spotbugsMain"),
        tasks.named("jacocoTestReport")
    )
}

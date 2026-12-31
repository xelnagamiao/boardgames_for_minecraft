plugins {
    id("java-library")
    id("net.neoforged.moddev.legacyforge")
}

val mcVersion = property("minecraft_version") as String
val forgeVersion = property("forge_version") as String
val modVersion = property("mod_version") as String
val javaVer = 17
val forgeMajor = forgeVersion.substringBefore(".")

version = "$modVersion+mc$mcVersion-forge"
group = property("maven_group") as String

base {
    archivesName.set("boardgames_for_minecraft")
}

repositories {
    mavenCentral()
    maven("https://maven.minecraftforge.net/")
}

val clientSourceSet = sourceSets.create("client") {
    compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().output + sourceSets.main.get().runtimeClasspath
}

sourceSets {
    main {
        resources.srcDir(rootProject.file("src/forge/resources"))
    }
    test {
        compileClasspath += sourceSets.main.get().compileClasspath
        runtimeClasspath += sourceSets.main.get().runtimeClasspath
    }
}

legacyForge {
    version = "$mcVersion-$forgeVersion"

    runs {
        create("client") {
            client()
        }
        create("server") {
            server()
        }
    }

    mods {
        create("boardgames_for_minecraft") {
            sourceSet(sourceSets.main.get())
            sourceSet(clientSourceSet)
        }
    }
}

mixin {
    add(sourceSets.main.get(), "boardgames_furniture.refmap.json")
    add(clientSourceSet, "boardgames_for_minecraft.refmap.json")
    config("boardgames_furniture.mixins.json")
    config("boardgames_for_minecraft.mixins.json")
}

dependencies {
    annotationProcessor("org.spongepowered:mixin:0.8.5:processor")
    "clientAnnotationProcessor"("org.spongepowered:mixin:0.8.5:processor")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.processResources {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    inputs.property("version", modVersion)
    inputs.property("minecraft_version", mcVersion)
    inputs.property("forge_version", forgeVersion)
    inputs.property("forge_major", forgeMajor)
    filesMatching("META-INF/mods.toml") {
        expand(
            "version" to modVersion,
            "minecraft_version" to mcVersion,
            "forge_version" to forgeVersion,
            "forge_major" to forgeMajor
        )
    }
    doLast {
        fileTree(destinationDir) { include("*.mixins.json") }.forEach { f ->
            val orig = f.readText(Charsets.UTF_8)
            var next = orig.replace("\"JAVA_21\"", "\"JAVA_17\"")
            if (f.name == "boardgames_for_minecraft.mixins.json" && !next.contains("\"refmap\"")) {
                next = next.replace("\"injectors\"", "\"refmap\": \"boardgames_for_minecraft.refmap.json\",\n  \"injectors\"")
            }
            if (f.name == "boardgames_furniture.mixins.json" && !next.contains("\"refmap\"")) {
                next = next.replace("\"injectors\"", "\"refmap\": \"boardgames_furniture.refmap.json\",\n  \"injectors\"")
            }
            if (next != orig) f.writeText(next, Charsets.UTF_8)
        }
        // 1.20.1 uses plural data pack directories
        val dataDir = destinationDir.resolve("data")
        if (dataDir.exists()) {
            dataDir.listFiles()?.filter { it.isDirectory }?.forEach { ns ->
                listOf(
                    "recipe" to "recipes",
                    "loot_table" to "loot_tables",
                    "advancement" to "advancements"
                ).forEach { (from, to) ->
                    val src = ns.resolve(from)
                    if (src.exists()) {
                        val dst = ns.resolve(to)
                        src.copyRecursively(dst, overwrite = true)
                        src.deleteRecursively()
                    }
                }
                val tagsDir = ns.resolve("tags")
                if (tagsDir.exists()) {
                    listOf("block" to "blocks", "item" to "items").forEach { (from, to) ->
                        val src = tagsDir.resolve(from)
                        if (src.exists()) {
                            val dst = tagsDir.resolve(to)
                            src.copyRecursively(dst, overwrite = true)
                            src.deleteRecursively()
                        }
                    }
                }
            }
        }
    }
}

tasks.named<Jar>("jar") {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(clientSourceSet.output)
    from(layout.buildDirectory.dir("mixin")) {
        include("*.refmap.json")
    }
    manifest {
        attributes(
            "MixinConfigs" to "boardgames_furniture.mixins.json,boardgames_for_minecraft.mixins.json"
        )
    }
    archiveFileName.set("boardgames_for_minecraft-${modVersion}+mc${mcVersion}-forge.jar")
}

java {
    sourceCompatibility = JavaVersion.toVersion(javaVer)
    targetCompatibility = JavaVersion.toVersion(javaVer)
    withSourcesJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(javaVer)
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
    systemProperty("java.io.tmpdir", layout.buildDirectory.dir("tmp/test").get().asFile.absolutePath)
    doFirst {
        layout.buildDirectory.dir("tmp/test").get().asFile.mkdirs()
    }
}

tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

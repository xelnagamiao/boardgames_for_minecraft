plugins {
    id("net.fabricmc.fabric-loom-remap")
}

val mcVersion = property("minecraft_version") as String
val loaderVersion = property("loader_version") as String
val fabricApiVersion = property("fabric_api_version") as String
val modVersion = property("mod_version") as String
val javaVer = if (mcVersion.startsWith("1.20")) 17 else 21

version = "$modVersion+mc$mcVersion-fabric"
group = property("maven_group") as String

base {
    archivesName.set("boardgames_for_minecraft")
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
}

loom {
    splitEnvironmentSourceSets()
    mods {
        create("boardgames_for_minecraft") {
            sourceSet(sourceSets.main.get())
            sourceSet(sourceSets.named("client").get())
        }
    }
}

sourceSets {
    main {
        resources.srcDir(rootProject.file("src/fabric/resources"))
    }
}

dependencies {
    minecraft("com.mojang:minecraft:$mcVersion")
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApiVersion")

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.processResources {
    inputs.property("version", modVersion)
    inputs.property("minecraft_version", mcVersion)
    inputs.property("loader_version", loaderVersion)
    inputs.property("fabric_api_version", fabricApiVersion)
    inputs.property("java_version", javaVer)
    filesMatching("fabric.mod.json") {
        expand(
            "version" to modVersion,
            "minecraft_version" to mcVersion,
            "loader_version" to loaderVersion,
            "fabric_api_version" to fabricApiVersion,
            "java_version" to javaVer
        )
    }
    doLast {
        if (javaVer == 17) {
            fileTree(destinationDir) { include("*.mixins.json") }.forEach { f ->
                val orig = f.readText(Charsets.UTF_8)
                val next = orig.replace("\"JAVA_21\"", "\"JAVA_17\"")
                if (next != orig) f.writeText(next, Charsets.UTF_8)
            }
        }
        if (mcVersion.startsWith("1.20")) {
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
        } else if (mcVersion != "1.21.1") {
            val recipeRoot = fileTree(destinationDir) { include("data/*/recipe/*.json") }
            val itemRe = Regex("""\{\s*"item"\s*:\s*"([^"]+)"\s*\}""")
            val tagRe = Regex("""\{\s*"tag"\s*:\s*"([^"]+)"\s*\}""")
            recipeRoot.forEach { f ->
                val orig = f.readText(Charsets.UTF_8)
                val next = tagRe.replace(itemRe.replace(orig, "\"$1\""), "\"#$1\"")
                if (next != orig) f.writeText(next, Charsets.UTF_8)
            }
        }
    }
}

tasks.named<org.gradle.jvm.tasks.Jar>("remapJar") {
    archiveFileName.set("boardgames_for_minecraft-${modVersion}+mc${mcVersion}-fabric.jar")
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

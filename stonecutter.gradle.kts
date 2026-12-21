plugins {
    id("dev.kikugie.stonecutter")
    id("net.fabricmc.fabric-loom-remap") version "1.20.2" apply false
    id("net.fabricmc.fabric-loom") version "1.20.2" apply false
    id("net.neoforged.moddev") version "2.0.150" apply false
    id("net.neoforged.moddev.legacyforge") version "2.0.150" apply false
}

stonecutter active "1.21.1-fabric"

stonecutter parameters {
    val loader = current.project.substringAfterLast('-')
    constants.match(loader, "fabric", "neoforge", "forge")

    replacements.string(eval(current.version, ">=1.21.11")) {
        replace("net.minecraft.resources.ResourceLocation", "net.minecraft.resources.Identifier")
        replace("ResourceLocation.fromNamespaceAndPath(", "Identifier.fromNamespaceAndPath(")
        replace("ResourceLocation.withDefaultNamespace(", "Identifier.withDefaultNamespace(")
        replace("ResourceLocation", "Identifier")
    }

    replacements.string(eval(current.version, "<1.21")) {
        replace("ResourceLocation.fromNamespaceAndPath(", "new ResourceLocation(")
        replace("ResourceLocation.withDefaultNamespace(", "new ResourceLocation(\"minecraft\", ")
    }

    replacements.string(eval(current.version, ">=26.1")) {
        replace("net.minecraft.client.gui.GuiGraphics", "net.minecraft.client.gui.GuiGraphicsExtractor")
        replace("(GuiGraphics ", "(GuiGraphicsExtractor ")
        replace(", GuiGraphics ", ", GuiGraphicsExtractor ")
        replace(".drawString(", ".text(")
        replace(".drawCenteredString(", ".centeredText(")
        replace("net.minecraft.client.renderer.state.CameraRenderState", "net.minecraft.client.renderer.state.level.CameraRenderState")
    }

    replacements.string(eval(current.version, ">=26.3")) {
        replace(".mulPose(Axis.", ".rotate(Axis.")
    }

    replacements.string(eval(current.version, ">=26.4")) {
        replace("net.minecraft.core.HolderLookup", "net.minecraft.core.HolderGetter")
        replace("HolderLookup.Provider", "HolderGetter.Provider")
    }
}

tasks.register<Copy>("collectJars") {
    group = "build"
    description = "Build all Stonecutter targets and collect release JARs into build/release."
    into(layout.buildDirectory.dir("release"))
    subprojects.forEach { sub ->
        dependsOn("${sub.path}:build")
        from(sub.layout.buildDirectory.dir("libs")) {
            include("boardgames_for_minecraft-*.jar")
            exclude("*-sources.jar", "*-dev.jar")
        }
    }
}

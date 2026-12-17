import io.papermc.paperweight.userdev.ReobfArtifactConfiguration

plugins {
    `java-library`
    id("io.papermc.paperweight.userdev") version "2.0.0-beta.23"
}

group = "dev.jpc"
version = "1.0.0"

repositories {
    mavenCentral()
}

dependencies {
    // Paper 26.3 con acceso a las clases internas (NMS, nombres de Mojang)
    paperweight.paperDevBundle("26.3.build.+")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

// Paper 26.x ya usa nombres de Mojang en runtime: el jar sale sin reobfuscar.
// Si el build se queja de esta linea, prueba con REOBF_PRODUCTION.
paperweight.reobfArtifactConfiguration = ReobfArtifactConfiguration.MOJANG_PRODUCTION

tasks {
    compileJava {
        options.release = 25
        options.encoding = "UTF-8"
    }
    processResources {
        filteringCharset = "UTF-8"
    }
}

plugins {
    java
    signing
    distribution
    `maven-publish`
    `java-test-fixtures`
    id("com.diffplug.spotless") version "8.12.0"
    id("org.omegat.gradle") version "2.0.0-rc2"
}

version = "1.0.0-rc0"

omegat {
    version = "6.1.1"
    pluginClass = "tokyo.northside.omegat.filters.sphinxpo.SphinxPoFilterPlugin"
}

configurations {
    testFixturesImplementation {
        extendsFrom(configurations["omegat"])
    }
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(11))
    }
}

dependencies {
    // when you want to bundle dependency; use packIntoJar
    // packIntoJar("org.slf4j:slf4j-api:2.0.17")
    implementation("org.slf4j:slf4j-api:2.0.17")
    implementation("commons-io:commons-io:2.19.0")
    implementation("org.apache.commons:commons-lang3:3.20.0")
    compileOnly("org.jspecify:jspecify:1.0.1")
    // org.openide.awt.Mnemonics, used by the options dialog copied from OmegaT.
    // OmegaT 6.1.1 ships this exact version but declares it with runtime scope only.
    compileOnly("org.omegat:lib-mnemonics:1.2")
    testFixturesApi("junit:junit:4.13.2")
    testFixturesApi("xmlunit:xmlunit:1.6")
    testFixturesApi("org.xmlunit:xmlunit-assertj3:2.13.0")
    testFixturesImplementation("org.jspecify:jspecify:1.0.1")
    testFixturesImplementation("commons-io:commons-io:2.19.0")
    testImplementation("org.slf4j:slf4j-nop:2.0.17")
    testImplementation("org.madlonkay.supertmxmerge:supertmxmerge:2.0.1")
    testImplementation("com.alibaba:fastjson:1.2.84")
}

distributions {
    main {
        contents {
            from(tasks["jar"], "README.md", "COPYING", "CHANGELOG.md")
        }
    }
}

val signKey = listOf("signingKey", "signing.keyId", "signing.gnupg.keyName").find {project.hasProperty(it)}
tasks.withType<Sign> {
    onlyIf { signKey != null }
}

signing {
    when (signKey) {
        "signingKey" -> {
            val signingKey: String? by project
            val signingPassword: String? by project
            useInMemoryPgpKeys(signingKey, signingPassword)
        }

        "signing.keyId" -> {/* do nothing */
        }

        "signing.gnupg.keyName" -> {
            useGpgCmd()
        }
    }
    sign(tasks.distZip.get())
    sign(tasks.jar.get())
}

val jar by tasks.getting(Jar::class) {
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
}

spotless {
    java {
        target(listOf("src/*/java/**/*.java"))
        // Files copied from OmegaT v6.1.1 keep the upstream formatting, so that
        // they can be diffed against org.omegat.filters2.po.PoFilter and friends
        // (and changes proposed back to OmegaT stay readable).
        targetExclude(
            "src/main/java/tokyo/northside/omegat/filters/sphinxpo/SphinxPoFilter.java",
            "src/main/java/tokyo/northside/omegat/filters/sphinxpo/SphinxPoOptionsDialog.java",
            "src/test/java/tokyo/northside/omegat/filters/sphinxpo/SphinxPoFilterTest.java",
        )
        removeUnusedImports()
        palantirJavaFormat()
        importOrder("org.omegat", "java", "javax", "", "\\#")
    }
}

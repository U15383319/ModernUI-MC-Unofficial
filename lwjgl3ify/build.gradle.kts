import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

sourceSets {
    named("main") {
        java.srcDir("../common/src/main/java")
        resources.srcDir("../common/src/main/resources")
    }
}

// Substitute Minecraft 1.7.10's ancient icu4j-core-mojang:51.2 with ICU4J 76.1 in dev/compile classpaths
// (production ShadowJar relocates com.ibm.icu -> icyllis.modernui.shadow.icu).
configurations.configureEach {
    resolutionStrategy.dependencySubstitution {
        substitute(module("com.ibm.icu:icu4j-core-mojang"))
            .using(module("com.ibm.icu:icu4j:76.1"))
            .because("Modern UI 3.13 requires ICU4J 76.1, which is compatible with MC 1.7.10's icu4j-core-mojang")
    }
}

tasks.named<Jar>("jar") {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from("../LICENSE")
    from("../THIRD_PARTY_NOTICES.txt")
}

tasks.withType<ShadowJar>().configureEach {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from("../LICENSE")
    from("../THIRD_PARTY_NOTICES.txt")
    // Prune unused fastutil primitive collections (~24MB -> ~200KB) while keeping
    // modernui-core, Arc3D, ICU4J, and SLF4J completely intact.
    minimize {
        exclude(dependency("dev.icyllis:.*"))
        exclude(dependency("com.ibm.icu:.*"))
        exclude(dependency("org.slf4j:.*"))
    }
    // Relocate ICU4J, SLF4J, and fastutil so they never clash with MC 1.7.10's ICU4J 51.2,
    // GTNHLib's fastutil, or other mods' SLF4J, while keeping icyllis.modernui.* and
    // icyllis.arc3d.* at their public API & Mixin coordinates.
    relocate("com.ibm.icu", "icyllis.modernui.shadow.icu")
    relocate("org.slf4j", "icyllis.modernui.shadow.slf4j")
    relocate("it.unimi.dsi.fastutil", "icyllis.modernui.shadow.fastutil")
    exclude("META-INF/versions/**", "module-info.class", "META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
}

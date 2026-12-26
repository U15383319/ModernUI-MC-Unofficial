plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

sourceSets {
    named("main") {
        java.srcDir("../common/src/main/java")
        resources.srcDir("../common/src/main/resources")
    }
}

tasks.named<Jar>("jar") {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from("../LICENSE")
    from("../THIRD_PARTY_NOTICES.txt")
}

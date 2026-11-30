plugins { kotlin("jvm") version "2.1.0" }

kotlin { jvmToolchain(17) }

// Tek parça çalıştırılabilir jar (Kotlin kütüphanesi içinde)
tasks.register<Jar>("fatJar") {
    archiveFileName.set("DijitsuKumanda.jar")
    manifest { attributes["Main-Class"] = "com.ercan.dijitsukumanda.pc.MainKt" }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from({ configurations.runtimeClasspath.get().filter { it.name.endsWith("jar") }.map { zipTree(it) } })
}

import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins {
    id("aap.conventions")
    alias(libs.plugins.shadow)
    alias(kelvinLibs.plugins.ktor)
    id("dev.detekt")
    application
}

application {
    mainClass.set("no.nav.aap.arenaoppslag.AppKt")
}

detekt {
    ignoreFailures = true
    autoCorrect = true
}

tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
    jvmTarget.set("21")
}

dependencies {

    // Overstyr versjoner ktor setter, for å få sikkerhetsfikser
    implementation(platform(libs.netty.bom))
    implementation(platform(libs.jackson.bom))
    // Overstyr versjoner logstash setter, for å få sikkerhetsfikser
    implementation(platform(kelvinLibs.jackson3.bom))

    implementation(project(":kontrakt"))
    implementation(libs.konfig)
    implementation(libs.kelvin.server)
    implementation(libs.kelvin.infrastructure)
    implementation(libs.tilgang.api.kontrakt)

    implementation(kelvinLibs.ktor.server.auth)
    implementation(kelvinLibs.ktor.server.auth.jwt)
    implementation(kelvinLibs.ktor.server.core)
    implementation(kelvinLibs.ktor.server.netty)
    implementation(kelvinLibs.ktor.server.metrics.micrometer)
    implementation(kelvinLibs.ktor.server.status.pages)
    implementation(kelvinLibs.ktor.server.content.negotiation)
    implementation(kelvinLibs.ktor.server.call.logging)
    implementation(kelvinLibs.ktor.server.call.id)

    implementation(kelvinLibs.ktor.client.cio)
    implementation(kelvinLibs.ktor.client.content.negotiation)

    implementation(kelvinLibs.ktor.serialization.jackson)
    implementation(kelvinLibs.jackson.datatype.jsr310)

    implementation(kelvinLibs.micrometer.prometheus)
    implementation(kelvinLibs.logback.classic)
    runtimeOnly(kelvinLibs.logstash.logback.encoder)

    implementation(kelvinLibs.caffeine)

    implementation(libs.oracle.ojdbc11)
    implementation(kelvinLibs.hikaricp)

    testImplementation(kotlin("test"))
    testImplementation(kelvinLibs.ktor.server.test.host)
    testImplementation(kelvinLibs.ktor.client.mock)
    testImplementation(kelvinLibs.nimbus.jose.jwt)
    // Bruk Kelvin-versjonen uten å trekke inn PostgreSQL-støtte i H2-testene.
    testImplementation(kelvinLibs.flyway.postgresql.map { "org.flywaydb:flyway-core:${it.version}" })
    testImplementation(kelvinLibs.assertj.core)
    testImplementation(libs.h2)
    testImplementation(kelvinLibs.mockk)
}

tasks {

    withType<ShadowJar> {
        // Duplikate class og ressurs-filer kan skape runtime-feil, fordi JVM-en velger den første på classpath
        // ved duplikater, og det kan være noe annet enn vår kode (og libs vi bruker) forventer.
        // Derfor logger vi en advarsel hvis vi oppdager duplikater.
        duplicatesStrategy = DuplicatesStrategy.WARN

        mergeServiceFiles()

        filesMatching(listOf("META-INF/io.netty.*", "META-INF/services/**", "META-INF/maven/**")) {
            // For disse filene fra upstream, antar vi at de er identiske hvis de har samme navn.
            // Merk at META-INF/maven/org.webjars/swagger-ui/pom.properties
            // brukes av com.papsign.ktor.openapigen.SwaggerUIVersion
            duplicatesStrategy = DuplicatesStrategy.INCLUDE
            // Vi beholder alle pom.properties fra Maven for å støtte generering av SBOM i Nais
        }

        // Helt unødvendige filer som ofte skaper duplikater
        val fjernDisseDuplikatene = listOf(
            "*.SF", "*.DSA", "*.RSA", // Signatur-filer som ikke trengs på runtime
            "*NOTICE*", "*LICENSE*", "*DEPENDENCIES*", "*README*", "*COPYRIGHT*", // til mennesker bare
            "proguard/**", // Proguard-konfigurasjoner som ikke trengs på runtime
            "com.android.tools/**" // Android build-filer som ikke trengs på runtime
        )
        fjernDisseDuplikatene.forEach { pattern -> exclude("META-INF/$pattern") }
    }
}

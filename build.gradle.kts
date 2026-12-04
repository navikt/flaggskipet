import com.adarshr.gradle.testlogger.theme.ThemeType
import org.gradle.api.file.DuplicatesStrategy

buildscript {
    dependencies {
        classpath(libs.flyway.database.postgresql)
    }
}

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ktor)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.flyway)
    alias(libs.plugins.test.logger)
}

group = "no.nav.flaggskipet"
version = "0.1.0"

application {
    mainClass.set("no.nav.flaggskipet.ApplicationKt")
}

kotlin {
    jvmToolchain(
        libs.versions.java
            .get()
            .toInt(),
    )
}

dependencies {
    // Aligns all Netty modules on 4.2.21.Final. Ktor 3.6.2 ships 4.2.20.Final, which has an accidental
    // glibc 2.33 requirement for native transports; remove when Ktor ships Netty 4.2.21.Final or newer.
    implementationPlatformWithKtorVersionCheck(
        bom = libs.netty.bom,
        expectedKtorVersion = "3.6.2",
    )

    constraints {
        implementation(libs.jackson3.core) {
            because(
                "GHSA-2m67-wjpj-xhg9, GHSA-6v53-7c9g-w56r, GHSA-72hv-8253-57qq, " +
                    "GHSA-7hhh-6rmp-j9qf, GHSA-p6pp-m3f8-5c89, GHSA-r7wm-3cxj-wff9",
            )
        }
        implementation(libs.jackson3.databind) {
            because(
                "GHSA-3pjw-73gf-8qr5, GHSA-5gvw-p9qm-jgwh, GHSA-5hh8-q8hv-fr38, " +
                    "GHSA-9fxm-vc8v-hj55, GHSA-cxp5-3px4-pw24, GHSA-gx83-3vf8-gh7j, " +
                    "GHSA-hgj6-7826-r7m5, GHSA-j3rv-43j4-c7qm, GHSA-q4xh-88c3-wmh7, " +
                    "GHSA-rcqc-6cw3-h962, GHSA-rmj7-2vxq-3g9f, GHSA-vvgp-rfg2-7rr6, " +
                    "GHSA-wjgm-6hv5-3cvf, GHSA-wv8q-qhhj-9h54",
            )
        }
    }

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.datetime)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.server.auth)
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.call.id)
    implementation(libs.ktor.server.call.logging)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.di)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.hikari)
    implementation(libs.exposed.core)
    implementation(libs.exposed.jdbc)
    implementation(libs.exposed.kotlin.datetime)
    implementation(libs.flyway.core)
    implementation(libs.flyway.database.postgresql)
    implementation(libs.postgresql)
    implementation(libs.logback.classic)
    implementation(libs.logstash.logback.encoder)
    implementation(libs.micrometer.registry.prometheus)

    testImplementation(libs.kotest.assertions.core)
    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.mockk)
    testImplementation(libs.exposed.migration.core)
    testImplementation(libs.exposed.migration.jdbc)

    constraints {
        testImplementation(libs.commons.compress) {
            because("Testcontainers 1.21.4 pulls commons-compress 1.24.0 transitively")
        }
    }
}

tasks {
    register("printVersion") {
        description = "Print the version of the app"
        doLast {
            println(project.version)
        }
    }

    test {
        useJUnitPlatform()
        testlogger {
            theme = ThemeType.MOCHA_PARALLEL
            showFullStackTraces = true
            showSimpleNames = true
        }
    }

    named("check") {
        dependsOn("ktlintCheck")
    }

    shadowJar {
        filesMatching("META-INF/services/**") {
            duplicatesStrategy = DuplicatesStrategy.WARN
        }
        mergeServiceFiles()
        archiveFileName.set("app.jar")
        archiveClassifier.set("")
        archiveVersion.set("")
    }
}

fun DependencyHandler.implementationPlatformWithKtorVersionCheck(
    bom: Provider<MinimalExternalModuleDependency>,
    expectedKtorVersion: String,
) {
    val currentKtorVersion = libs.versions.ktor.get()
    check(currentKtorVersion == expectedKtorVersion) {
        "Review the ${bom.get().module} platform before changing Ktor from $expectedKtorVersion to $currentKtorVersion"
    }
    add("implementation", platform(bom))
}

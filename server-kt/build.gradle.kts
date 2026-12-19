plugins {
    kotlin("jvm") version "2.0.21"
    kotlin("plugin.serialization") version "2.0.21"
    application
}

repositories { mavenCentral() }

val ktor = "3.0.3"

// firebase-admin pulls some Netty modules at 4.2 while Ktor 3.0.x runs on Netty 4.1. A mix of the two makes the
// web server close every connection ("empty reply"). Keep ALL of Netty on 4.1 and drop the two 4.2-only modules.
// NettyEngineTest starts the real server, so this breaks the build if the versions clash again.
configurations.all {
    exclude(group = "io.netty", module = "netty-codec-base")
    exclude(group = "io.netty", module = "netty-codec-compression")
}

dependencies {
    implementation(enforcedPlatform("io.netty:netty-bom:4.1.116.Final"))
    implementation("io.ktor:ktor-server-core-jvm:$ktor")
    implementation("io.ktor:ktor-server-netty-jvm:$ktor")
    implementation("io.ktor:ktor-server-content-negotiation-jvm:$ktor")
    implementation("io.ktor:ktor-serialization-kotlinx-json-jvm:$ktor")
    implementation("io.ktor:ktor-server-cors-jvm:$ktor")
    implementation("io.ktor:ktor-server-html-builder-jvm:$ktor")
    implementation("io.ktor:ktor-client-core-jvm:$ktor")
    implementation("io.ktor:ktor-client-cio-jvm:$ktor")
    // Live voice module (relay between the phone and Gemini Live)
    implementation("io.ktor:ktor-server-websockets-jvm:$ktor")
    implementation("io.ktor:ktor-client-websockets-jvm:$ktor")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
    implementation("com.anthropic:anthropic-java:3.19.0")
    implementation("com.google.firebase:firebase-admin:9.12.0")
    implementation("ch.qos.logback:logback-classic:1.5.12")

    testImplementation(kotlin("test"))
    testImplementation("io.ktor:ktor-server-test-host-jvm:$ktor")
    testImplementation("io.ktor:ktor-client-mock:$ktor")
}

application { mainClass.set("app.saathi.server.MainKt") }

tasks.test { useJUnitPlatform() }

// Low memory friendly: the dev laptop often has little free RAM.
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
tasks.withType<JavaCompile>().configureEach { options.release.set(17) }

// SPDX-License-Identifier: LGPL-2.1-or-later
plugins {
    id("org.fcitx.fcitx5.android.lib-convention")
    alias(libs.plugins.kotlin.serialization)
}

val revision = file("revision").readText().trim()
val arm64 = "arm64-v8a" in (project.buildAbiOverride?.split(",") ?: Versions.supportedABIs)
val nativeDir = layout.buildDirectory.dir("native")

extensions.configure<com.android.build.api.dsl.LibraryExtension> {
    namespace = "org.fcitx.tinyasr"
    buildFeatures.buildConfig = true
    defaultConfig {
        buildConfigField("String", "REVISION", "\"$revision\"")
        consumerProguardFiles("consumer-rules.pro")
    }
    if (arm64) sourceSets["main"].jniLibs.srcDir(nativeDir.get().dir("jni").asFile)
}

if (arm64) {
    val ndk = androidComponents.sdkComponents.sdkDirectory.get().dir("ndk/${project.ndkVersion}")
    val buildTinyAsr by tasks.registering(Exec::class) {
        commandLine("bash", "build.sh", nativeDir.get().asFile, ndk.asFile)
    }
    tasks.named("preBuild") { dependsOn(buildTinyAsr) }
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
}

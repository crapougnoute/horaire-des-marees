plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

// Le cœur Rust compilé pour la machine (cargo build --release dans rust/) est utilisé par les tests s'il existe :
// RustEquivalenceTest vérifie alors que Rust et Kotlin donnent les mêmes résultats.
tasks.test {
    systemProperty("java.library.path", rootProject.file("rust/target/release").absolutePath)
}

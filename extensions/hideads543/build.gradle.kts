extension {
    name = "extensions/hideads543.mpe"
}

android {
    namespace = "app.fblite.extension.hideads543"
}

dependencies {
    compileOnly(project(":extensions:hideads543:stub"))
}

apply(from = rootProject.file("gradle/rename-obfuscated-classes.gradle.kts"))

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
        val testDeps = File(rootDir, "test-deps-maven")
        if (testDeps.exists()) {
            maven { url = uri(testDeps) }
        }
    }
}

rootProject.name = "netsky"
include(":core")
include(":app")

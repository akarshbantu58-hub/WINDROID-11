pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "WinDroid11"
include(":app")
include(":qube-android-lib")
project(":qube-android-lib").projectDir = file("third_party/QubeVM/qube-android-lib")

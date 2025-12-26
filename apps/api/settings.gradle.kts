pluginManagement {
  repositories {
    gradlePluginPortal()
    mavenCentral()
  }
}

dependencyResolutionManagement {
  repositories {
    mavenCentral()
  }
}

rootProject.name = "musicstreaming-api"

include("app")
include("modules:shared-kernel")
include("modules:identity")

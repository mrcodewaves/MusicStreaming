plugins {
  kotlin("jvm") version "1.9.25" apply false
  kotlin("plugin.spring") version "1.9.25" apply false
  id("org.springframework.boot") version "3.3.6" apply false
  id("io.spring.dependency-management") version "1.1.6" apply false
  id("org.jlleitschuh.gradle.ktlint") version "12.1.1" apply false
}

subprojects {
  group = "com.musicstreaming"
  version = "0.1.0-SNAPSHOT"

  repositories {
    mavenCentral()
  }
}

tasks.register("ktlintCheck") {
  dependsOn(
    allprojects
      .filterNot { it == rootProject }
      .map { it.tasks.matching { task -> task.name == "ktlintCheck" } },
  )
}

tasks.register("ktlintFormat") {
  dependsOn(
    allprojects
      .filterNot { it == rootProject }
      .map { it.tasks.matching { task -> task.name == "ktlintFormat" } },
  )
}

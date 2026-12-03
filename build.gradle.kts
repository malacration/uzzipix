plugins {
	kotlin("jvm") version "2.4.21"
	kotlin("plugin.spring") version "2.4.21"
	id("org.springframework.boot") version "4.1.2"
	id("io.spring.dependency-management") version "1.1.7"
	id("org.owasp.dependencycheck") version "12.2.2"
}

group = "br.andrew"
version = findProperty("projectVersion")?.toString() ?: "0.0.1-SNAPSHOT"
description = "Projeto para gerar pix para varias contas no banco uzzipay"

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(25)
	}
}

dependencyCheck {
	failBuildOnCVSS = 7.0f
	failOnError = true
	formats = listOf("HTML", "JSON")
	System.getenv("NVD_API_KEY")?.takeIf { it.isNotBlank() }?.let { nvd.apiKey = it }
	// CI runs dependencyCheckUpdate as its own step, then analyzes with -PnvdAutoUpdate=false.
	findProperty("nvdAutoUpdate")?.toString()?.toBooleanStrictOrNull()?.let { autoUpdate = it }
}

repositories {
	mavenCentral()
}

dependencies {
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.jetbrains.kotlin:kotlin-reflect")
	implementation("tools.jackson.module:jackson-module-kotlin")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
	compilerOptions {
		freeCompilerArgs.addAll("-Xjsr305=strict")
	}
}

tasks.withType<Test> {
	useJUnitPlatform()
}

import org.jetbrains.kotlin.gradle.plugin.getKotlinPluginVersion

// Build-time only: the dependency-check plugin classpath pulls vulnerable releases of these
// libraries (GitHub advisories, HIGH/MEDIUM). Raise them to the patched versions; nothing here goes
// into the application jar.
buildscript {
	dependencies {
		classpath(platform("com.fasterxml.jackson:jackson-bom:2.22.4"))
		constraints {
			classpath("com.google.guava:guava:33.8.0-jre")
			classpath("org.jsoup:jsoup:1.24.1")
			classpath("org.json:json:20260814")
		}
	}
}

plugins {
	kotlin("jvm") version "2.4.21"
	kotlin("plugin.spring") version "2.4.21"
	id("org.springframework.boot") version "4.1.2"
	id("io.spring.dependency-management") version "1.1.7"
	id("org.owasp.dependencycheck") version "13.0.0"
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

// The Kotlin plugin creates kotlinAbiValidationCompatClasspath (ABI validation, unused here) with
// kotlin-build-tools-impl "strictly 2.4.0", affected by CVE-2026-53914 (fixed in 2.4.20). It is not
// packaged, but dependency-check scans it; align it with the project's Kotlin plugin version.
configurations.matching { it.name == "kotlinAbiValidationCompatClasspath" }.configureEach {
	resolutionStrategy.dependencySubstitution {
		listOf("kotlin-build-tools-impl", "kotlin-build-tools-cri-impl", "kotlin-compiler-runner").forEach {
			substitute(module("org.jetbrains.kotlin:$it"))
				.using(module("org.jetbrains.kotlin:$it:${getKotlinPluginVersion()}"))
				.because("CVE-2026-53914: build tools < 2.4.20")
		}
	}
}

tasks.withType<Test> {
	useJUnitPlatform()
}

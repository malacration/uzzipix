package br.andrew.uzzipix

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class UzzipixApplication

fun main(args: Array<String>) {
	runApplication<UzzipixApplication>(*args)
}

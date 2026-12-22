package com.locomm.server

import org.springframework.boot.fromApplication
import org.springframework.boot.with

/** `./gradlew bootTestRun --args='--spring.profiles.active=local'` 로 도커 PostgreSQL까지 함께 띄운다. */
fun main(args: Array<String>) {
    fromApplication<ServerApplication>().with(LocalDatabase::class).run(*args)
}

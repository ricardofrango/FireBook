package com.ricardofrango.firebook

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
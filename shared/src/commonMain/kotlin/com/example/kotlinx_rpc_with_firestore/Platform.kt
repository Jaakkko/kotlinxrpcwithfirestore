package com.example.kotlinx_rpc_with_firestore

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

package com.example.kotlinx_rpc_with_firestore

import greeter.Greeter
import greeter.HelloRequest
import greeter.invoke
import kotlinx.rpc.grpc.client.GrpcClient
import kotlinx.rpc.withService

fun createGreeter(): Greeter {
    val client = GrpcClient("localhost", 50051) {
        credentials = plaintext()
    }
    return client.withService<Greeter>()
}

// Makes one call so the gRPC core actually runs. No server is needed: an UNAVAILABLE error is fine.
suspend fun callGreeter(): String =
    try {
        createGreeter().sayHello(HelloRequest { name = "test" }).message
    } catch (e: Exception) {
        "gRPC call failed as expected without a server: ${e.message}"
    }

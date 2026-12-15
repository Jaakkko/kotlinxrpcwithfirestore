package com.example.kotlinx_rpc_with_firestore

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertNotNull

class SharedLogicIOSTest {

    @Test
    fun linksKotlinxRpcGrpcAndFirestore() {
        assertNotNull(firestoreClassName())
        println(runBlocking { callGreeter() })
    }
}

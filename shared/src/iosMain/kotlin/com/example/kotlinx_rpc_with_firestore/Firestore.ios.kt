package com.example.kotlinx_rpc_with_firestore

import kotlinx.cinterop.ExperimentalForeignApi
import swiftPMImport.Kotlinxrpcwithfirestore.shared.FIRFirestore

// Only references the Firestore class so that the linker keeps Firestore and its gRPC core.
@OptIn(ExperimentalForeignApi::class)
fun firestoreClassName(): String = FIRFirestore.toString()

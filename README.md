# kotlinx-rpc gRPC + Firebase Firestore on iOS: two gRPC C cores in one binary

Reproducer for [Kotlin/kotlinx-rpc#858](https://github.com/Kotlin/kotlinx-rpc/issues/858).

`kotlinx-rpc-grpc-core-shim` bundles its own prebuilt gRPC C core (1.81.1). Firebase Firestore for iOS depends on
`grpc-binary` (1.83.1), which is another gRPC C core. When both are linked into one iOS binary, the process aborts.

## Setup

- Template: Kotlin Multiplatform wizard (Compose Multiplatform, Android + iOS), module `:shared`, static framework.
- kotlinx-rpc `0.11.0-grpc-191` (`rpc { protoc() }`), one service in
  [`greeter.proto`](shared/src/commonMain/proto/greeter.proto), used from
  [`GreeterClient.kt`](shared/src/commonMain/kotlin/com/example/kotlinx_rpc_with_firestore/GreeterClient.kt).
- Firebase Firestore iOS SDK `13.3.0` added with the Kotlin Gradle plugin's SwiftPM import (`swiftPMDependencies` in
  [`shared/build.gradle.kts`](shared/build.gradle.kts)). Only the `FIRFirestore` class is referenced
  ([`Firestore.ios.kt`](shared/src/iosMain/kotlin/com/example/kotlinx_rpc_with_firestore/Firestore.ios.kt)).
  Firebase is never configured, so no `GoogleService-Info.plist` is needed.

| Component | Version |
|---|---|
| Kotlin | 2.5.0 |
| Gradle | 9.9.3 |
| kotlinx-rpc | 0.11.0-grpc-191 |
| kotlinx-rpc-grpc-core-shim | 1.81.1-3 |
| firebase-ios-sdk | 13.3.0 |
| grpc-binary (from Firestore) | 1.83.1 |
| Xcode | 27.0 |

## 1. iOS test: abort during static initialization

```shell
./gradlew :shared:iosSimulatorArm64Test
```

Expected: the test runs. Actual, before any test runs:

```
WARNING: All log messages before absl::InitializeLog() is called are written to STDERR
E0000 00:00:1797357768.883252 1787287 metrics.cc:49] Metric name grpc.lb.wrr.rr_fallback has already been registered.
Child process terminated with signal 6: Abort trap
```

The test binary contains two copies of some gRPC static initializers:

```shell
$ nm shared/build/bin/iosSimulatorArm64/debugTest/test.kexe | grep GLOBAL__sub_I | awk '{print $3}' | sort | uniq -c | sort -rn | head -2
   2 __GLOBAL__sub_I_weighted_round_robin.cc
   2 __GLOBAL__sub_I_stacktrace.cc
```

## 2. iOS app: abort on the first gRPC call

The app calls the service once on start ([`App.kt`](shared/src/commonMain/kotlin/com/example/kotlinx_rpc_with_firestore/App.kt)).
No server is needed: without one, the call should fail with `UNAVAILABLE`.

Open `iosApp/iosApp.xcodeproj` in Xcode and run it on a simulator. The app starts (the linker picked a different set of
duplicate objects here, so the metrics registration doesn't collide), but creating the channel aborts:

```
F0000 00:00:1797358131.018648 1808726 dual_ref_counted.h:99] Check failed: strong_refs > 0u (0 vs. 0)
*** Check failure stack trace: ***
    @        0x107531fc8  absl::lts_20250512::log_internal::LogMessage::SendToLog()
    @        0x107531f68  absl::lts_20250512::log_internal::LogMessage::Flush()
    @        0x107590dfc  grpc_core::DualRefCounted<>::Unref()
    @        0x1075d2428  grpc_core::RefCountedPtr<>::~RefCountedPtr()
    @        0x1075d8634  grpc_core::ChannelCreate()
    @        0x1075fd654  grpc_core::CreateHttp2Channel()
    @        0x1075fe830  grpc_core::(anonymous namespace)::Chttp2Transport::ChannelCreate()
    @        0x1075d8c28  grpc_core::CreateClientEndpointChannel()
    @        0x1075da074  grpc_channel_create
    @        0x10909f484  kfun:kotlinx.rpc.grpc.client.internal.NativeManagedChannel#<init>(...)
    @        0x109094858  kfun:kotlinx.rpc.grpc.client.internal.NativeManagedChannelBuilder#buildChannel(){}...
    @        0x1090867a8  kfun:kotlinx.rpc.grpc.client.GrpcClient#internal
    @        0x109086644  kfun:kotlinx.rpc.grpc.client#GrpcClient(kotlin.String;kotlin.Int;...){}kotlinx.rpc.grpc.client.GrpcClient
```

## Control: without Firestore

Remove the `swiftPMDependencies { ... }` block from `shared/build.gradle.kts`, delete `Firestore.ios.kt`, and remove the
`firestoreClassName()` line from
[`SharedLogicIOSTest.kt`](shared/src/iosTest/kotlin/com/example/kotlinx_rpc_with_firestore/SharedLogicIOSTest.kt).
Then `./gradlew :shared:iosSimulatorArm64Test` passes, the test binary has one copy of each initializer, and the call
fails normally:

```
gRPC call failed as expected without a server: UNAVAILABLE: failed to connect to all addresses; last error: UNKNOWN: ipv4:127.0.0.1:50051: (domain:NSPOSIXErrorDomain, code:61, description:The operation couldn’t be completed. Connection refused)
```

Android (grpc-java with `grpc-okhttp`) is not affected: `./gradlew :shared:testAndroidHostTest` passes.

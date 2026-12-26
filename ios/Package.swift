// swift-tools-version: 6.0

import PackageDescription

// SwiftPM records the minimum iOS as the SDK version, which makes iOS scale the app up like an old one.
let sdkVersion = ["-platform_version", Context.environment["LINK_PLATFORM"] ?? "ios", "17.0", "27.0"]

let package = Package(
    name: "Hestia",
    platforms: [.iOS(.v17)],
    products: [
        .library(name: "Hestia", targets: ["Hestia"]),
    ],
    targets: [
        .target(
            name: "Hestia",
            dependencies: ["Shared"],
            linkerSettings: [.unsafeFlags(sdkVersion.flatMap { ["-Xlinker", $0] })]
        ),
        .binaryTarget(name: "Shared", path: "Shared.xcframework"),
    ]
)

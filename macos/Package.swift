// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "WellBeMac",
    platforms: [
        .macOS(.v14)
    ],
    products: [
        .library(name: "WellBeCore", targets: ["WellBeCore"]),
        .executable(name: "WellBeMacApp", targets: ["WellBeMacApp"])
    ],
    targets: [
        .target(
            name: "WellBeCore",
            path: "Sources/WellBeCore"
        ),
        .executableTarget(
            name: "WellBeMacApp",
            dependencies: ["WellBeCore"],
            path: "Sources/WellBeMacApp"
        )
    ]
)

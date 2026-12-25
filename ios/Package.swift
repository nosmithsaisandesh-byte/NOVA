// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "NOVA",
    platforms: [.iOS(.v17)],
    products: [
        .library(name: "NOVACore", targets: ["NOVACore"])
    ],
    targets: [
        .target(
            name: "NOVACore",
            path: "Sources/NOVACore"
        ),
        .testTarget(
            name: "NOVACoreTests",
            dependencies: ["NOVACore"],
            path: "Tests/NOVACoreTests"
        )
    ]
)

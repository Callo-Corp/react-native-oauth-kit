// swift-tools-version: 5.9

import PackageDescription

let package = Package(
  name: "RNOAuthKit",
  platforms: [.iOS(.v15)],
  products: [
    .library(name: "RNOAuthKit", targets: ["RNOAuthKit"])
  ],
  dependencies: [
    .package(url: "https://github.com/google/GoogleSignIn-iOS.git", from: "10.1.0")
  ],
  targets: [
    .target(
      name: "RNOAuthKit",
      dependencies: [
        .product(name: "GoogleSignIn", package: "GoogleSignIn-iOS")
      ],
      path: "ios",
      exclude: ["Tests", "RCTOAuthKit.h", "RCTOAuthKit.mm"],
      sources: ["OAuthKitError.swift", "RandomString.swift", "Google", "Apple"]
    ),
    .testTarget(
      name: "RNOAuthKitTests",
      dependencies: ["RNOAuthKit"],
      path: "ios/Tests"
    ),
  ]
)

// swift-tools-version: 5.9

import PackageDescription

let package = Package(
  name: "RNOAuthKit",
  platforms: [.iOS(.v15)],
  products: [
    .library(name: "RNOAuthKit", targets: ["RNOAuthKit"])
  ],
  targets: [
    .target(
      name: "RNOAuthKit",
      path: "ios",
      exclude: ["Tests", "RCTOAuthKit.h", "RCTOAuthKit.mm"],
      sources: ["OAuthKit.swift"]
    ),
    .testTarget(
      name: "RNOAuthKitTests",
      dependencies: ["RNOAuthKit"],
      path: "ios/Tests"
    ),
  ]
)

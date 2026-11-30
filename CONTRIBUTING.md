# Contributing

Contributions are always welcome, no matter how large or small!

We want this community to be friendly and respectful to each other. Please follow it in all your interactions with the project. Before contributing, please read the [code of conduct](./CODE_OF_CONDUCT.md).

## Commit message convention

We follow the [conventional commits specification](https://www.conventionalcommits.org/en) for our commit messages:

- `fix`: bug fixes, e.g. fix crash due to deprecated method.
- `feat`: new features, e.g. add new method to the module.
- `refactor`: code refactor, e.g. migrate from class components to hooks.
- `docs`: changes into documentation, e.g. add usage example for the module..
- `test`: adding or updating tests, e.g. add integration tests using detox.
- `chore`: tooling changes, e.g. change CI config.

## Releasing on GitHub

This package is not published to npm. Apps install it straight from GitHub, and `prepare` runs `pnpm build` on install:

```sh
npm version <patch|minor|major>
git push --follow-tags
pnpm add github:Callo-Corp/react-native-oauth-kit#v<version>
```

Only the files listed under `files` in `package.json` are installed: the compiled `dist/`, the type definitions with the codegen spec in `types/`, the Kotlin and Swift sources, the Objective-C++ glue, the Android manifest and the podspec. `scripts/`, the tests and the standalone Gradle and Swift Package files are not installed: they only serve contributors.

## Project layout

Each provider lives in its own folder on every platform, and the TurboModule only forwards calls to it:

| Layer         | Shared                                                                                                       | Google                                     | Apple                                    |
| ------------- | ------------------------------------------------------------------------------------------------------------ | ------------------------------------------ | ---------------------------------------- |
| TypeScript    | `src/index.ts`, `src/types.ts`, `src/codegen/NativeOAuthKit.ts`                                              | `src/google.ts`                            | `src/apple.ts`                           |
| Kotlin        | `OAuthKitModule.kt`, `OAuthKitPackage.kt`, `OAuthKitError.kt`, `RandomString.kt` in `com.callocorp.oauthkit` | `com.callocorp.oauthkit.google.GoogleAuth` | `com.callocorp.oauthkit.apple.AppleAuth` |
| Swift         | `ios/OAuthKitError.swift`, `ios/RandomString.swift`                                                          | `ios/Google/GoogleAuth.swift`              | `ios/Apple/AppleAuth.swift`              |
| Objective-C++ | `ios/RCTOAuthKit.h`, `ios/RCTOAuthKit.mm`                                                                    |                                            |                                          |

A new provider adds its methods to the codegen spec, a folder next to `google` on each platform, and one forwarding method per spec method in `OAuthKitModule.kt` and `RCTOAuthKit.mm`. List its Swift folder in `react-native-oauth-kit.podspec`, `Package.swift`, the `files` of `package.json` and the paths of `.github/workflows/objective-cpp.yml`.

## Scripts

The `package.json` file contains various scripts for common tasks:

- `pnpm install`: setup project by installing dependencies.
- `pnpm build`: compile TypeScript to `dist/` and `types/`, and copy the codegen spec to `types/codegen`.
- `pnpm codegen`: build and run React Native codegen, to validate the spec and inspect the generated native interfaces.
- `pnpm typecheck`: type-check files with TypeScript.
- `pnpm lint`: lint files with ESLint.
- `pnpm format:check`: check formatting with Prettier.
- `pnpm test`: run the TypeScript tests and the type check.
- `pnpm test:ts`: run the TypeScript unit tests with Vitest, with 100% coverage.
- `pnpm test:android`: run the Kotlin unit tests with Robolectric; needs JDK 17 and the Android SDK.
- `pnpm test:ios`: run the Swift unit tests with XCTest on an iOS simulator; needs macOS and Xcode.

## Example app

`example/` is a bare React Native CLI app linked to the library with `link:..`. Metro resolves the library from `src/`, so JavaScript changes reload without a build. Native code is compiled from `android/` and `ios/`, and codegen reads the spec from `types/codegen`, so build the library before installing pods or running the app:

```sh
pnpm install
pnpm build
cd example
pnpm install
cd ios && bundle install && bundle exec pod install && cd ..
pnpm android
pnpm ios
```

Run `pnpm build` again after changing `src/codegen/NativeOAuthKit.ts`.

The example reads the OAuth client IDs from `example/.env` through [`react-native-dotenv`](https://github.com/goatandsheep/react-native-dotenv), imported as `@env`. Copy `example/.env.example` to `example/.env` and fill it in. `.env` is git-ignored, so client IDs never get committed. Babel inlines the values when it bundles, so restart Metro with `pnpm start --reset-cache` after changing them. The Android client is not needed in `.env`: Google matches it by package name and SHA-1. The reversed iOS client ID still goes in `example/ios/OAuthKitExample/Info.plist`, because a plist cannot read `.env`.

## Continuous integration

Each language has its own workflow in `.github/workflows`:

- `typescript.yml`: ESLint, Prettier, type check, Vitest and codegen.
- `kotlin.yml`: ktlint through Spotless, Android lint and Robolectric unit tests.
- `swift.yml`: `swift format lint --strict` and XCTest on an iOS simulator.
- `objective-cpp.yml`: `clang-format --Werror` and a build of a new React Native app that installs the packed library, which compiles the podspec, the Swift module and the Objective-C++ glue for iOS.

The Kotlin and Objective-C++ workflows also run the end-to-end test in `e2e/` on an Android emulator and an iOS simulator. `e2e/App.tsx` calls the library and reports each result to `e2e/run.mjs`, which asserts them. CI devices have no Google or Apple account, so the test checks argument validation, Google sign out, that a real Google sign in reaches Credential Manager (Android, closed with Back to get `E_CANCELLED`) or the URL scheme check (iOS), and that Apple sign in opens the Auth Tab (Android, `E_CANCELLED` after Back, or `E_UNSUPPORTED` when the emulator browser is too old for Auth Tab) or reaches the system sheet (iOS).

# AGENTS.md

## Development Commands

Format and Linting

```bash
# TypeScript
pnpm format
pnpm lint:fix

# Objective-C++
clang-format -i ios/*.h ios/*.mm

# Swift
swift format --in-place --recursive ios Package.swift

# Kotlin
cd android && ./gradlew spotlessApply lintDebug
```

Checks

```bash
pnpm typecheck
pnpm test
pnpm build
pnpm codegen
pnpm test:android
pnpm test:ios
```

## Code Style

### Prefer Simple Code

Always choose the simplest, most straightforward solution over a clever one.

Do not create abstractions (layers, wrappers, helpers, utilities, services, factories, adapters, interfaces, hooks, design patterns) unless they solve a concrete, current problem.

Do not extract code just to make functions shorter. Avoid helpers for logic used only once, unless the extraction significantly improves readability.

Prefer direct, explicit code, clear control flow, small focused changes, and existing project patterns.

The goal is code that is easy to read, debug, and maintain, not maximum abstraction or reuse.

### Prefer Block-Style Conditionals

Avoid inline `if` statements and other compressed control flow.

Do not write:

```ts
if (condition) doSomething();
```

```kotlin
if (condition) doSomething()
```

```swift
guard let location else { return }
```

```objc
if (condition) [self doSomething];
```

Prefer:

```ts
if (condition) {
  doSomething();
}
```

The same applies to every language in the repository.

Kotlin:

```kotlin
if (condition) {
  doSomething()
}
```

Swift:

```swift
if condition {
  doSomething()
}

guard let location else {
  return
}
```

Objective-C++:

```objc
if (condition) {
  [self doSomething];
}
```

### Avoid Crowded Code

Use blank lines to separate distinct logical steps (declarations, transformations, validation, side effects, control flow, return). Keep closely related statements grouped together.

Bad:

```ts
const user = getUser();
const permissions = getPermissions(user);
const settings = getSettings(user);
const result = processUser(user, permissions, settings);
saveResult(result);
return result;
```

Better:

```ts
const user = getUser();
const permissions = getPermissions(user);
const settings = getSettings(user);

const result = processUser(user, permissions, settings);

saveResult(result);

return result;
```

Do not separate every line mechanically.

Bad:

```ts
const firstName = user.firstName;

const lastName = user.lastName;

const fullName = `${firstName} ${lastName}`;
```

Better:

```ts
const firstName = user.firstName;
const lastName = user.lastName;

const fullName = `${firstName} ${lastName}`;
```

The goal is balance: code should be easy to scan vertically, neither crowded nor fragmented. These rules apply equally to TypeScript, Kotlin, Swift and Objective-C++.

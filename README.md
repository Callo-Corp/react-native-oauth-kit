# @callo-corp/react-native-oauth-kit

OAuth sign in for React Native with support for multiple providers through a
single API. Built as a TurboModule (New Architecture) with **Kotlin** on Android
and **Swift** on iOS.

| Provider | Android                                                                        | iOS                                                       |
| -------- | ------------------------------------------------------------------------------ | --------------------------------------------------------- |
| Google   | Credential Manager with Sign in with Google (`googleid` 1.2)                   | Google Sign-In SDK 10                                     |
| Apple    | Sign in with Apple web flow with PKCE in an Auth Tab (`androidx.browser` 1.10) | `ASAuthorizationAppleIDProvider` (AuthenticationServices) |

## Installation

Install the library:

```sh
# npm
npm install github:Callo-Corp/react-native-oauth-kit#v1.0.1

# yarn
yarn add github:Callo-Corp/react-native-oauth-kit#v1.0.1

# pnpm
pnpm add github:Callo-Corp/react-native-oauth-kit#v1.0.1
```

The package is built on install by its `prepare` script. pnpm 10 only runs
build scripts of dependencies listed in `onlyBuiltDependencies`, so with pnpm
add it to your `package.json`:

```json
"pnpm": {
  "onlyBuiltDependencies": ["@callo-corp/react-native-oauth-kit"]
}
```

Then install the pods:

```sh
cd ios && bundle exec pod install
```

The module is autolinked on both platforms. It requires the New Architecture,
React Native 0.76 or newer and iOS 15 or newer.

## Google

Sign in with Google returns a Google **ID token** (a signed JWT). Send it to your
backend and verify it there; never trust the profile fields on the client alone.

### 1. Create the OAuth clients

In the [Google Cloud console](https://console.cloud.google.com/apis/credentials)
of your project, create these OAuth client IDs:

| Client          | Used for                                                                                                                                                                                                            |
| --------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Web application | `webClientId`. Every ID token is issued for this client (its `aud` claim), on Android and on iOS, so the backend verifies a single audience.                                                                        |
| Android         | Not passed to the library, but required: Google only signs in an app whose package name and SHA-1 certificate fingerprint match an Android client. Create one per signing key (debug, upload and Play App Signing). |
| iOS             | `iosClientId`, with the bundle ID of the app.                                                                                                                                                                       |

Get the SHA-1 fingerprints with `cd android && ./gradlew signingReport`, and the
Play App Signing one from the Play Console.

### 2. Android

Nothing to add to the manifest. The device needs Google Play services.

### 3. iOS

Register the **reversed iOS client ID** as a URL scheme in `Info.plist`. For the
client `1234-abcd.apps.googleusercontent.com`:

```xml
<key>CFBundleURLTypes</key>
<array>
  <dict>
    <key>CFBundleURLSchemes</key>
    <array>
      <string>com.googleusercontent.apps.1234-abcd</string>
    </array>
  </dict>
</array>
```

Without it, `signIn` rejects with `E_INVALID_ARGUMENT` and a message naming the
missing scheme.

### 4. Sign in

```ts
import OAuthKit from "@callo-corp/react-native-oauth-kit";

try {
  const { idToken, nonce, email } = await OAuthKit.google.signIn({
    webClientId: "1234-web.apps.googleusercontent.com",
    iosClientId: "1234-abcd.apps.googleusercontent.com",
  });

  await fetch("https://api.example.com/auth/google", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ idToken, nonce }),
  });
} catch (error) {
  const { code } = error as { code?: string };

  if (code === "E_CANCELLED") {
    return;
  }

  throw error;
}
```

| Option        | Required | Description                                                                                                                                    |
| ------------- | -------- | ---------------------------------------------------------------------------------------------------------------------------------------------- |
| `webClientId` | Yes      | Web application client ID. It becomes the `aud` claim of the ID token.                                                                         |
| `iosClientId` | On iOS   | iOS client ID. Ignored on Android.                                                                                                             |
| `nonce`       | No       | Value placed in the `nonce` claim of the ID token. Pass one issued by your backend to prevent replays. A random one is generated when omitted. |

On Android the user picks an account in the Credential Manager bottom sheet; on
iOS a Google web page opens in an authentication session. Only one sign in runs
at a time.

The promise resolves a `GoogleSignInResult`:

| Field        | Type             | Description                                                    |
| ------------ | ---------------- | -------------------------------------------------------------- |
| `idToken`    | `string`         | Google ID token. Verify it on the backend.                     |
| `nonce`      | `string`         | Nonce inside the ID token, the given one or the generated one. |
| `email`      | `string`         | Email of the Google account.                                   |
| `name`       | `string \| null` | Full name.                                                     |
| `givenName`  | `string \| null` | Given name.                                                    |
| `familyName` | `string \| null` | Family name.                                                   |
| `photoUrl`   | `string \| null` | Profile picture URL.                                           |

### 5. Sign out

```ts
await OAuthKit.google.signOut();
```

It clears the account selected for the app (Credential Manager state on
Android, the Google Sign-In session on iOS), so the next sign in shows the
account picker again. It does not sign the user out of your own backend.

## Apple

Sign in with Apple returns an Apple **ID token** (a signed JWT) and an
**authorization code**. iOS uses the native Apple sheet; Android opens Apple's
web page in an [Auth Tab](https://developer.chrome.com/docs/android/custom-tabs/guide-auth-tab).

### 1. Apple Developer setup

| Identifier                     | Used for                                                                                                                    |
| ------------------------------ | --------------------------------------------------------------------------------------------------------------------------- |
| App ID with Sign in with Apple | iOS. Add the **Sign in with Apple** capability to the app target in Xcode.                                                  |
| Services ID                    | Android. Enable Sign in with Apple on it, group it with the App ID, and register its domain and return URL (`redirectUri`). |

Users who sign in on both platforms get the same `user` ID as long as the
Services ID is grouped with the App ID.

### 2. Android

Apple only redirects to an HTTPS URL and, when it is asked for the name and the
email, it sends the result as a form `POST` (`response_mode=form_post`). An app
cannot receive that `POST`, so the `redirectUri` must be an endpoint of your own
that answers it with a redirect to the app:

1. Apple posts `code`, `id_token`, `state` and, on the first sign in only,
   `user` (a JSON string with the name), or `error` when the user cancels.
2. Your endpoint responds with `303 See Other` to
   `<callbackScheme>://callback?` followed by the same fields, URL-encoded.
3. The Auth Tab catches the custom scheme and returns to the app.

Nothing has to be added to the app manifest: the library declares the
`<queries>` entry it needs to find the browser. The Auth Tab needs a browser
that supports it, such as Chrome 137 or newer. Otherwise `signIn` rejects with
`E_UNSUPPORTED`.

### 3. Sign in

```ts
import OAuthKit from "@callo-corp/react-native-oauth-kit";

try {
  const { idToken, authorizationCode, user, email } =
    await OAuthKit.apple.signIn({
      android: {
        serviceId: "com.example.signin",
        redirectUri: "https://example.com/apple/callback",
        callbackScheme: "example",
      },
    });
} catch (error) {
  const { code } = error as { code?: string };

  if (code === "E_CANCELLED") {
    return;
  }

  throw error;
}
```

| Option                   | Required   | Description                                                                                            |
| ------------------------ | ---------- | ------------------------------------------------------------------------------------------------------ |
| `nonce`                  | No         | Value placed in the `nonce` claim of the ID token. A random one is generated when omitted.             |
| `android.serviceId`      | On Android | Services ID. It becomes the `aud` claim of the ID token on Android; on iOS the `aud` is the bundle ID. |
| `android.redirectUri`    | On Android | HTTPS return URL registered on the Services ID, answered by your endpoint as described above.          |
| `android.callbackScheme` | On Android | Custom scheme your endpoint redirects to. Use one that only your app uses.                             |

The promise resolves an `AppleSignInResult`:

| Field               | Type             | Description                                                                                                                                       |
| ------------------- | ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------- |
| `idToken`           | `string`         | Apple ID token.                                                                                                                                   |
| `authorizationCode` | `string`         | Single use code, valid for five minutes, to exchange at Apple's `/auth/token` endpoint for a refresh token.                                       |
| `nonce`             | `string`         | Nonce inside the ID token, the given one or the generated one.                                                                                    |
| `user`              | `string`         | Stable Apple user ID (the `sub` claim).                                                                                                           |
| `email`             | `string \| null` | Email from the ID token, possibly an `@privaterelay.appleid.com` relay address. `null` when the user never shared it.                             |
| `givenName`         | `string \| null` | Given name. Apple only sends it on the first sign in.                                                                                             |
| `familyName`        | `string \| null` | Family name. Apple only sends it on the first sign in.                                                                                            |
| `codeVerifier`      | `string \| null` | Android only: PKCE verifier of the `code_challenge` sent to Apple. Pass it as `code_verifier` when exchanging `authorizationCode`. `null` on iOS. |

Store the name the first time: later sign ins return `null` for it. On Android
the library also checks that `state` and the ID token `nonce` match the request
before resolving.

There is no `signOut` for Apple: Apple keeps no session in the app. The user
revokes access in the Apple Account settings.

## Random strings

`createRandomString` returns 43 URL-safe characters (`A-Z`, `a-z`, `0-9`, `-`,
`_`) built from 32 bytes of the platform's secure random generator, the same
one the library uses for nonces, `state` and PKCE verifiers. It is synchronous,
so it also works for IDs:

```ts
import OAuthKit from "@callo-corp/react-native-oauth-kit";

const nonce = OAuthKit.createRandomString();
```

## Error codes

Rejections are `Error`s with a `code` property, typed as `OAuthKitErrorCode`:

| Code                      | Meaning                                                                                                                                        |
| ------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------- |
| `E_INVALID_ARGUMENT`      | A required option is empty, or on iOS the reversed client ID URL scheme is missing.                                                            |
| `E_IN_PROGRESS`           | Another sign in is still running.                                                                                                              |
| `E_CANCELLED`             | The user closed the sign in.                                                                                                                   |
| `E_NO_CREDENTIAL`         | Android only: Credential Manager has no Google account to offer.                                                                               |
| `E_NO_UI`                 | There is no foreground Activity (Android) or presented view controller (iOS) to show the sign in from.                                         |
| `E_UNEXPECTED_CREDENTIAL` | Android only: Credential Manager returned a credential that is not a Google ID token.                                                          |
| `E_INVALID_CREDENTIAL`    | The provider returned an ID token that cannot be read, no ID token at all, or, for Apple on Android, a `state` or `nonce` that does not match. |
| `E_SIGN_IN_FAILED`        | The provider refused the sign in, or it could not start. The message comes from the provider, for example a client ID or SHA-1 mismatch.       |
| `E_SIGN_OUT_FAILED`       | Android only: Credential Manager could not clear its state.                                                                                    |
| `E_UNSUPPORTED`           | The library was called on the web, or Apple sign in on Android found no browser that supports Auth Tab.                                        |

## Troubleshooting

- **Android `E_SIGN_IN_FAILED` with "Developer console is not set up
  correctly"**: no Android client matches the package name and the SHA-1 of the
  key that signed the installed build, or `webClientId` is not a Web
  application client of the same project.
- **Android `E_CANCELLED` right after choosing an account**: Google Play
  services reports a client it does not recognise as a cancellation (logcat
  shows `[16] Account reauth failed`). Check the same client ID and SHA-1
  setup as above.
- **iOS `E_INVALID_ARGUMENT` naming a URL scheme**: add that scheme to
  `CFBundleURLSchemes` as shown above.
- **Apple on Android stays on Apple's page after signing in**: the
  `redirectUri` endpoint must answer the `POST` with a redirect to
  `<callbackScheme>://…`, and the scheme must match `android.callbackScheme`.
- **Apple on Android rejects with `E_SIGN_IN_FAILED` "Apple returned
  invalid_client"**: the Services ID, its domain or its return URL is not set up
  as described above.
- **The ID token is rejected by the backend**: verify it with the Web client ID
  as the audience, on both platforms.

## Example app

[`example/`](example) shows the full flow. Copy `example/.env.example` to
`example/.env`, fill in the Google client IDs and, for Apple on Android, the
`APPLE_*` variables, add the reversed iOS client ID to
`example/ios/OAuthKitExample/Info.plist`, then follow
[CONTRIBUTING.md](CONTRIBUTING.md#example-app) to run it.

## License

MIT. See [LICENSE](LICENSE).

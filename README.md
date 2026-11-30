# @callo-corp/react-native-oauth-kit

OAuth sign in for React Native with support for multiple providers through a
single API. Built as a TurboModule (New Architecture) with **Kotlin** on Android
and **Swift** on iOS.

> This library is under active development. The API is not stable yet.

| Provider | Android                                                      | iOS                   |
| -------- | ------------------------------------------------------------ | --------------------- |
| Google   | Credential Manager with Sign in with Google (`googleid` 1.2) | Google Sign-In SDK 10 |
| Apple    | Planned                                                      | Planned               |

## Installation

```sh
pnpm add github:Callo-Corp/react-native-oauth-kit#v<version>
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

### Verify the ID token on the backend

Use a Google library such as `google-auth-library` for Node.js:

```ts
import { OAuth2Client } from "google-auth-library";

const client = new OAuth2Client();

const ticket = await client.verifyIdToken({
  idToken,
  audience: "1234-web.apps.googleusercontent.com",
});
const payload = ticket.getPayload();

if (payload?.nonce !== expectedNonce) {
  throw new Error("Invalid nonce");
}

// payload.sub is the stable Google account ID. Use it, not the email, as the user key.
```

### 5. Sign out

```ts
await OAuthKit.google.signOut();
```

It clears the account selected for the app (Credential Manager state on
Android, the Google Sign-In session on iOS), so the next sign in shows the
account picker again. It does not sign the user out of your own backend.

## Error codes

Rejections are `Error`s with a `code` property, typed as `OAuthKitErrorCode`:

| Code                      | Meaning                                                                                                                                         |
| ------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------- |
| `E_INVALID_ARGUMENT`      | A required option is empty, or on iOS the reversed client ID URL scheme is missing.                                                             |
| `E_IN_PROGRESS`           | Another sign in is still running.                                                                                                               |
| `E_CANCELLED`             | The user closed the sign in.                                                                                                                    |
| `E_NO_CREDENTIAL`         | Android only: Credential Manager has no Google account to offer.                                                                                |
| `E_NO_UI`                 | There is no foreground Activity (Android) or presented view controller (iOS) to show the sign in from.                                          |
| `E_UNEXPECTED_CREDENTIAL` | Android only: Credential Manager returned a credential that is not a Google ID token.                                                           |
| `E_INVALID_CREDENTIAL`    | Google returned an ID token that cannot be read, or no ID token at all.                                                                         |
| `E_SIGN_IN_FAILED`        | Google refused the sign in, or Credential Manager could not start it. The message comes from Google, for example a client ID or SHA-1 mismatch. |
| `E_SIGN_OUT_FAILED`       | Android only: Credential Manager could not clear its state.                                                                                     |
| `E_UNSUPPORTED`           | The library was called on the web.                                                                                                              |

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
- **The ID token is rejected by the backend**: verify it with the Web client ID
  as the audience, on both platforms.

## Example app

[`example/`](example) shows the full flow. Copy `example/.env.example` to
`example/.env`, fill in `GOOGLE_WEB_CLIENT_ID` and `GOOGLE_IOS_CLIENT_ID`, add the
reversed iOS client ID to `example/ios/OAuthKitExample/Info.plist`, then follow
[CONTRIBUTING.md](CONTRIBUTING.md#example-app) to run it.

## License

MIT. See [LICENSE](LICENSE).

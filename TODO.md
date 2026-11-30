# TODO

## Example App

- [x] Add `example/`, a bare React Native CLI app linked to the library with
      `link:..`, to test the library on Android and iOS.

## Oauth Google

- [x] Implement complete Google sign in on Android and iOS, using Credential
      Manager with Sign in with Google (`androidx.credentials` and
      `googleid`) on Android and the Google Sign-In SDK on iOS.

## Oauth Apple

- [x] Implement complete Apple sign in on Android and iOS, using
      `ASAuthorizationAppleIDProvider` from AuthenticationServices on iOS and the
      Sign in with Apple web flow with PKCE through Auth Tab (`androidx.browser`)
      on Android.

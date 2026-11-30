import NativeOAuthKit from "./codegen/NativeOAuthKit";
import type { OAuthKit } from "./types";

const apple: OAuthKit["apple"] = {
  signIn: (options = {}) =>
    NativeOAuthKit.signInWithApple({
      nonce: options.nonce ?? null,
      android: options.android ?? null,
    }),
};

export default apple;

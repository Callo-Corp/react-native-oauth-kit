import NativeOAuthKit from "./codegen/NativeOAuthKit";
import type { OAuthKit } from "./types";

export type * from "./types";

const oauthKit: OAuthKit = {
  google: {
    signIn: options =>
      NativeOAuthKit.signInWithGoogle({
        webClientId: options.webClientId,
        iosClientId: options.iosClientId ?? null,
        nonce: options.nonce ?? null,
      }),

    signOut: () => NativeOAuthKit.signOutFromGoogle(),
  },
};

export default oauthKit;

import apple from "./apple";
import NativeOAuthKit from "./codegen/NativeOAuthKit";
import google from "./google";
import type { OAuthKit } from "./types";

export type * from "./types";

const oauthKit: OAuthKit = {
  google,
  apple,
  createRandomString: () => NativeOAuthKit.createRandomString(),
};

export default oauthKit;

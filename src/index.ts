import apple from "./apple";
import google from "./google";
import type { OAuthKit } from "./types";

export type * from "./types";

const oauthKit: OAuthKit = {
  google,
  apple,
};

export default oauthKit;

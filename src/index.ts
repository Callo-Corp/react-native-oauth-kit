import google from "./google";
import type { OAuthKit } from "./types";

export type * from "./types";

const oauthKit: OAuthKit = {
  google,
};

export default oauthKit;

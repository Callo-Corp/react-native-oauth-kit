import type { OAuthKit } from "./types";

export type * from "./types";

function unsupported(): Promise<never> {
  const error = Object.assign(
    new Error("OAuth Kit is not supported on the web"),
    { code: "E_UNSUPPORTED" },
  );

  return Promise.reject(error);
}

const oauthKit: OAuthKit = {
  google: {
    signIn: unsupported,
    signOut: unsupported,
  },
  apple: {
    signIn: unsupported,
  },
};

export default oauthKit;

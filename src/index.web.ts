import type { OAuthKit } from "./types";

export type * from "./types";

function unsupported(): Promise<never> {
  const error = Object.assign(
    new Error("OAuth Kit is not supported on the web"),
    { code: "E_UNSUPPORTED" },
  );

  return Promise.reject(error);
}

function createRandomString(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(32));

  return btoa(String.fromCharCode(...bytes))
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/, "");
}

const oauthKit: OAuthKit = {
  google: {
    signIn: unsupported,
    signOut: unsupported,
  },
  apple: {
    signIn: unsupported,
  },
  createRandomString,
};

export default oauthKit;

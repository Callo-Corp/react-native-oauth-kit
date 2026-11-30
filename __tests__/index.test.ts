import { beforeEach, describe, expect, it, vi } from "vitest";

import OAuthKit, { type GoogleSignInResult } from "../src/index";

const nativeModule = vi.hoisted(() => ({
  signInWithGoogle: vi.fn(),
  signOutFromGoogle: vi.fn(async () => {}),
  createRandomString: vi.fn(() => "random"),
}));

vi.mock("react-native", () => ({
  TurboModuleRegistry: { getEnforcing: () => nativeModule },
}));

const result: GoogleSignInResult = {
  idToken: "id-token",
  nonce: "nonce",
  email: "user@example.com",
  name: "Ada Lovelace",
  givenName: "Ada",
  familyName: "Lovelace",
  photoUrl: null,
};

describe("index.ts", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("should sign in with Google with every option", async () => {
    nativeModule.signInWithGoogle.mockResolvedValueOnce(result);

    await expect(
      OAuthKit.google.signIn({
        webClientId: "web",
        iosClientId: "ios",
        nonce: "nonce",
      }),
    ).resolves.toEqual(result);
    expect(nativeModule.signInWithGoogle).toHaveBeenCalledWith({
      webClientId: "web",
      iosClientId: "ios",
      nonce: "nonce",
    });
  });

  it("should send null for the omitted Google options", async () => {
    nativeModule.signInWithGoogle.mockResolvedValueOnce(result);

    await OAuthKit.google.signIn({ webClientId: "web" });

    expect(nativeModule.signInWithGoogle).toHaveBeenCalledWith({
      webClientId: "web",
      iosClientId: null,
      nonce: null,
    });
  });

  it("should propagate native Google sign in failures", async () => {
    nativeModule.signInWithGoogle.mockRejectedValueOnce(
      Object.assign(new Error("cancelled"), { code: "E_CANCELLED" }),
    );

    await expect(
      OAuthKit.google.signIn({ webClientId: "web" }),
    ).rejects.toMatchObject({ code: "E_CANCELLED" });
  });

  it("should sign out from Google", async () => {
    await OAuthKit.google.signOut();

    expect(nativeModule.signOutFromGoogle).toHaveBeenCalledTimes(1);
  });

  it("should create a random string natively", () => {
    expect(OAuthKit.createRandomString()).toBe("random");
    expect(nativeModule.createRandomString).toHaveBeenCalledTimes(1);
  });
});

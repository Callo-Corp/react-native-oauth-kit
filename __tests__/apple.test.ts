import { beforeEach, describe, expect, it, vi } from "vitest";

import OAuthKit, { type AppleSignInResult } from "../src/index";

const nativeModule = vi.hoisted(() => ({
  signInWithApple: vi.fn(),
}));

vi.mock("react-native", () => ({
  TurboModuleRegistry: { getEnforcing: () => nativeModule },
}));

const result: AppleSignInResult = {
  idToken: "id-token",
  authorizationCode: "code",
  nonce: "nonce",
  user: "001234.abcd",
  email: "user@privaterelay.appleid.com",
  givenName: "Ada",
  familyName: "Lovelace",
  codeVerifier: null,
};

const android = {
  serviceId: "com.example.signin",
  redirectUri: "https://example.com/apple/callback",
  callbackScheme: "example",
};

describe("apple.ts", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("should sign in with Apple with every option", async () => {
    nativeModule.signInWithApple.mockResolvedValueOnce(result);

    await expect(
      OAuthKit.apple.signIn({ nonce: "nonce", android }),
    ).resolves.toEqual(result);
    expect(nativeModule.signInWithApple).toHaveBeenCalledWith({
      nonce: "nonce",
      android,
    });
  });

  it("should send null for the omitted Apple options", async () => {
    nativeModule.signInWithApple.mockResolvedValueOnce(result);

    await OAuthKit.apple.signIn();

    expect(nativeModule.signInWithApple).toHaveBeenCalledWith({
      nonce: null,
      android: null,
    });
  });

  it("should propagate native Apple sign in failures", async () => {
    nativeModule.signInWithApple.mockRejectedValueOnce(
      Object.assign(new Error("cancelled"), { code: "E_CANCELLED" }),
    );

    await expect(OAuthKit.apple.signIn()).rejects.toMatchObject({
      code: "E_CANCELLED",
    });
  });
});

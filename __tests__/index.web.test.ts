import { describe, expect, it } from "vitest";

import OAuthKit from "../src/index.web";

describe("index.web.ts", () => {
  it("should reject Google sign in as unsupported", async () => {
    await expect(
      OAuthKit.google.signIn({ webClientId: "web" }),
    ).rejects.toMatchObject({ code: "E_UNSUPPORTED" });
  });

  it("should reject Google sign out as unsupported", async () => {
    await expect(OAuthKit.google.signOut()).rejects.toMatchObject({
      code: "E_UNSUPPORTED",
    });
  });

  it("should reject Apple sign in as unsupported", async () => {
    await expect(OAuthKit.apple.signIn()).rejects.toMatchObject({
      code: "E_UNSUPPORTED",
    });
  });

  it("should create unique url safe random strings from 32 bytes", () => {
    const first = OAuthKit.createRandomString();
    const second = OAuthKit.createRandomString();

    expect(first).toMatch(/^[A-Za-z0-9_-]{43}$/);
    expect(first).not.toBe(second);
  });
});

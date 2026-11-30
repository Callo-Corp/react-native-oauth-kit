import { describe, expect, it, vi } from "vitest";

const { getEnforcing, nativeModule } = vi.hoisted(() => {
  const hoistedNativeModule = { signInWithGoogle: () => {} };

  return {
    nativeModule: hoistedNativeModule,
    getEnforcing: vi.fn((_name: string) => hoistedNativeModule),
  };
});

vi.mock("react-native", () => ({
  TurboModuleRegistry: { getEnforcing },
}));

describe("NativeOAuthKit.ts", () => {
  it("should load the TurboModule registered as NativeOAuthKit", async () => {
    const { default: NativeOAuthKit } =
      await import("../../src/codegen/NativeOAuthKit.js");

    expect(getEnforcing).toHaveBeenCalledWith("NativeOAuthKit");
    expect(NativeOAuthKit).toBe(nativeModule);
  });
});

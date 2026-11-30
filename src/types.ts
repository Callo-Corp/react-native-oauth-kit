import type {
  AppleAndroidOptions,
  AppleSignInResult,
  GoogleSignInResult,
} from "./codegen/NativeOAuthKit";

export type { AppleAndroidOptions, AppleSignInResult, GoogleSignInResult };

export type GoogleSignInOptions = {
  webClientId: string;
  iosClientId?: string;
  nonce?: string;
};

export type AppleSignInOptions = {
  nonce?: string;
  android?: AppleAndroidOptions;
};

export type OAuthKitErrorCode =
  | "E_INVALID_ARGUMENT"
  | "E_IN_PROGRESS"
  | "E_CANCELLED"
  | "E_NO_CREDENTIAL"
  | "E_NO_UI"
  | "E_UNEXPECTED_CREDENTIAL"
  | "E_INVALID_CREDENTIAL"
  | "E_SIGN_IN_FAILED"
  | "E_SIGN_OUT_FAILED"
  | "E_UNSUPPORTED";

export type OAuthKit = {
  google: {
    signIn(options: GoogleSignInOptions): Promise<GoogleSignInResult>;
    signOut(): Promise<void>;
  };
  apple: {
    signIn(options?: AppleSignInOptions): Promise<AppleSignInResult>;
  };
  createRandomString(): string;
};

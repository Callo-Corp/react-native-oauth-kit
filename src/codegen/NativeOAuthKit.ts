import type { TurboModule } from "react-native";
import { TurboModuleRegistry } from "react-native";

export type GoogleSignInOptions = {
  webClientId: string;
  iosClientId: string | null;
  nonce: string | null;
};

export type GoogleSignInResult = {
  idToken: string;
  nonce: string;
  email: string;
  name: string | null;
  givenName: string | null;
  familyName: string | null;
  photoUrl: string | null;
};

export type AppleAndroidOptions = {
  serviceId: string;
  redirectUri: string;
  callbackScheme: string;
};

export type AppleSignInOptions = {
  nonce: string | null;
  android: AppleAndroidOptions | null;
};

export type AppleSignInResult = {
  idToken: string;
  authorizationCode: string;
  nonce: string;
  user: string;
  email: string | null;
  givenName: string | null;
  familyName: string | null;
  codeVerifier: string | null;
};

export interface Spec extends TurboModule {
  signInWithGoogle(options: GoogleSignInOptions): Promise<GoogleSignInResult>;
  signOutFromGoogle(): Promise<void>;
  signInWithApple(options: AppleSignInOptions): Promise<AppleSignInResult>;
  createRandomString(): string;
}

export default TurboModuleRegistry.getEnforcing<Spec>("NativeOAuthKit");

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

export interface Spec extends TurboModule {
  signInWithGoogle(options: GoogleSignInOptions): Promise<GoogleSignInResult>;
  signOutFromGoogle(): Promise<void>;
}

export default TurboModuleRegistry.getEnforcing<Spec>("NativeOAuthKit");

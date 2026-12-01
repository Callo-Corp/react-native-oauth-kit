import { useEffect } from "react";
import { Platform, StyleSheet, Text, View } from "react-native";
import OAuthKit from "@callo-corp/react-native-oauth-kit";

const EVENTS_URL = "http://localhost:8099/events";

const CLIENT_ID = "123-e2e.apps.googleusercontent.com";

function report(name: string, payload: unknown) {
  const request = new XMLHttpRequest();

  request.open("POST", EVENTS_URL);
  request.setRequestHeader("Content-Type", "application/json");
  request.send(JSON.stringify({ name, payload }));
}

function toPayload(error: unknown) {
  const { code, message } = error as { code?: string; message?: string };

  return { code, message };
}

async function runEndToEndTest() {
  try {
    await OAuthKit.google.signIn({ webClientId: " " });
    report("error", "an empty webClientId was accepted");
  } catch (error) {
    report("invalidArgument", toPayload(error));
  }

  await OAuthKit.google.signOut();
  report("signedOut", null);

  report("signInStarted", null);

  try {
    const result = await OAuthKit.google.signIn({
      webClientId: CLIENT_ID,
      iosClientId: Platform.OS === "ios" ? CLIENT_ID : undefined,
    });
    report("error", `sign in resolved ${JSON.stringify(result)}`);
  } catch (error) {
    report("signIn", toPayload(error));
  }

  if (Platform.OS === "android") {
    try {
      await OAuthKit.apple.signIn();
      report("error", "Apple sign in without Android options was accepted");
    } catch (error) {
      report("appleInvalidArgument", toPayload(error));
    }
  }

  report("appleSignInStarted", null);

  try {
    const result = await OAuthKit.apple.signIn({
      android: {
        serviceId: "com.callocorp.oauthkit.e2e",
        redirectUri: "https://example.com/apple/callback",
        callbackScheme: "oauthkite2e",
      },
    });
    report("error", `Apple sign in resolved ${JSON.stringify(result)}`);
  } catch (error) {
    report("appleSignIn", toPayload(error));
  }
}

export default function App() {
  useEffect(() => {
    report("ready", { platform: Platform.OS });

    runEndToEndTest().catch(error => {
      report("error", error instanceof Error ? error.message : error);
    });
  }, []);

  return (
    <View style={styles.screen}>
      <Text>OAuth Kit end-to-end test</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    alignItems: "center",
    justifyContent: "center",
  },
});

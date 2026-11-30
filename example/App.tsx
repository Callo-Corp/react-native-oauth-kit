import { useState } from "react";
import {
  Button,
  Platform,
  ScrollView,
  StatusBar,
  StyleSheet,
  Text,
  useColorScheme,
  View,
} from "react-native";
import OAuthKit from "@callo-corp/react-native-oauth-kit";
import {
  APPLE_CALLBACK_SCHEME,
  APPLE_REDIRECT_URI,
  APPLE_SERVICE_ID,
  GOOGLE_IOS_CLIENT_ID,
  GOOGLE_WEB_CLIENT_ID,
} from "@env";
import {
  SafeAreaProvider,
  useSafeAreaInsets,
} from "react-native-safe-area-context";

function App() {
  const isDarkMode = useColorScheme() === "dark";

  return (
    <SafeAreaProvider>
      <StatusBar barStyle={isDarkMode ? "light-content" : "dark-content"} />
      <AppContent />
    </SafeAreaProvider>
  );
}

function AppContent() {
  const safeAreaInsets = useSafeAreaInsets();
  const isDarkMode = useColorScheme() === "dark";

  const [output, setOutput] = useState("Not signed in");

  async function signIn() {
    if (!GOOGLE_WEB_CLIENT_ID || GOOGLE_WEB_CLIENT_ID.startsWith("YOUR_")) {
      setOutput("Set GOOGLE_WEB_CLIENT_ID in example/.env (see .env.example)");

      return;
    }

    setOutput("Signing in…");

    try {
      const result = await OAuthKit.google.signIn({
        webClientId: GOOGLE_WEB_CLIENT_ID,
        iosClientId: GOOGLE_IOS_CLIENT_ID,
      });

      setOutput(JSON.stringify(result, null, 2));
    } catch (error) {
      const { code, message } = error as { code?: string; message: string };

      setOutput(`${code}: ${message}`);
    }
  }

  async function signInWithApple() {
    if (
      Platform.OS === "android" &&
      (!APPLE_SERVICE_ID || APPLE_SERVICE_ID.startsWith("YOUR_"))
    ) {
      setOutput("Set the APPLE_* variables in example/.env (see .env.example)");

      return;
    }

    setOutput("Signing in…");

    try {
      const result = await OAuthKit.apple.signIn({
        android: {
          serviceId: APPLE_SERVICE_ID ?? "",
          redirectUri: APPLE_REDIRECT_URI ?? "",
          callbackScheme: APPLE_CALLBACK_SCHEME ?? "",
        },
      });

      setOutput(JSON.stringify(result, null, 2));
    } catch (error) {
      const { code, message } = error as { code?: string; message: string };

      setOutput(`${code}: ${message}`);
    }
  }

  async function signOut() {
    try {
      await OAuthKit.google.signOut();

      setOutput("Signed out");
    } catch (error) {
      const { code, message } = error as { code?: string; message: string };

      setOutput(`${code}: ${message}`);
    }
  }

  return (
    <View
      style={[
        styles.container,
        {
          paddingTop: safeAreaInsets.top,
          paddingBottom: safeAreaInsets.bottom,
        },
      ]}
    >
      <Text style={[styles.title, isDarkMode && styles.lightText]}>
        OAuth Kit
      </Text>

      <View style={styles.buttons}>
        <Button title="Sign in with Google" onPress={signIn} />
        <Button title="Sign in with Apple" onPress={signInWithApple} />
        <Button title="Sign out from Google" onPress={signOut} />
      </View>

      <ScrollView>
        <Text
          testID="output"
          style={[styles.output, isDarkMode && styles.lightText]}
          selectable
        >
          {output}
        </Text>
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    paddingHorizontal: 24,
  },
  title: {
    fontSize: 24,
    fontWeight: "600",
    marginVertical: 24,
  },
  buttons: {
    gap: 12,
    marginBottom: 24,
  },
  output: {
    fontFamily: "monospace",
  },
  lightText: {
    color: "#fff",
  },
});

export default App;

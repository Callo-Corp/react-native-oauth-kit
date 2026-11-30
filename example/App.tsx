import { useState } from "react";
import {
  Button,
  ScrollView,
  StatusBar,
  StyleSheet,
  Text,
  useColorScheme,
  View,
} from "react-native";
import OAuthKit from "@callo-corp/react-native-oauth-kit";
import {
  SafeAreaProvider,
  useSafeAreaInsets,
} from "react-native-safe-area-context";

// Replace with the OAuth client IDs of your Google Cloud project.
// See "Google" in the library README.
const GOOGLE_WEB_CLIENT_ID = "YOUR_WEB_CLIENT_ID.apps.googleusercontent.com";
const GOOGLE_IOS_CLIENT_ID = "YOUR_IOS_CLIENT_ID.apps.googleusercontent.com";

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
        <Button title="Sign out" onPress={signOut} />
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

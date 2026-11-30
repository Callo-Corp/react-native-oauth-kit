/**
 * @format
 */

import React from "react";
import ReactTestRenderer from "react-test-renderer";
import App from "../App";

jest.mock("@callo-corp/react-native-oauth-kit", () => ({
  google: { signIn: jest.fn(), signOut: jest.fn() },
  apple: { signIn: jest.fn() },
}));

test("renders correctly", async () => {
  await ReactTestRenderer.act(() => {
    ReactTestRenderer.create(<App />);
  });
});

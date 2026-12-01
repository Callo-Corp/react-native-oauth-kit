import { execFileSync, spawn } from "node:child_process";
import { createWriteStream } from "node:fs";
import http from "node:http";

const platform = process.argv[2];
const appID = process.env.E2E_APP_ID;
const deviceID = process.env.E2E_DEVICE_ID;

const FIRST_EVENT_TIMEOUT_MS = 240000;
const EVENT_TIMEOUT_MS = 60000;

const events = [];

function run(command, args) {
  console.log(`$ ${command} ${args.join(" ")}`);

  const output = execFileSync(command, args, {
    encoding: "utf8",
    timeout: 30000,
  });

  console.log(output.trim());

  return output;
}

function assert(condition, message) {
  if (!condition) {
    throw new Error(message);
  }
}

function findEvent(name) {
  const errorEvent = events.find(event => event.name === "error");

  if (errorEvent) {
    throw new Error(
      `App reported an error: ${JSON.stringify(errorEvent.payload)}`,
    );
  }

  return events.find(event => event.name === name);
}

async function waitForEvent(name, timeoutMs, onTick = () => {}) {
  const deadline = Date.now() + timeoutMs;

  while (Date.now() < deadline) {
    const event = findEvent(name);

    if (event) {
      console.log(`✓ ${name} ${JSON.stringify(event.payload)}`);

      return event;
    }

    onTick();

    await new Promise(resolve => setTimeout(resolve, 2000));
  }

  throw new Error(`Timed out waiting for ${name}`);
}

async function startEventServer() {
  const server = http.createServer((request, response) => {
    let body = "";

    request.on("data", chunk => {
      body += chunk;
    });

    request.on("end", () => {
      const event = JSON.parse(body);

      console.log(`event ${JSON.stringify(event)}`);
      events.push(event);

      response.end();
    });
  });

  await new Promise((resolve, reject) => {
    server.once("error", reject);
    server.listen(8099, resolve);
  });

  return server;
}

function launchApp() {
  if (platform === "android") {
    run("adb", ["reverse", "tcp:8081", "tcp:8081"]);
    run("adb", ["reverse", "tcp:8099", "tcp:8099"]);
    const launch = run("adb", [
      "shell",
      "am",
      "start",
      "-W",
      "-n",
      `${appID}/.MainActivity`,
    ]);

    assert(/Status: ok/.test(launch), `Android app failed to start: ${launch}`);
    assert(
      run("adb", ["shell", "pidof", appID]).trim(),
      "Android app process is not running",
    );

    return;
  }

  run("xcrun", ["simctl", "launch", deviceID, appID]);
}

async function testGoogleSignIn() {
  const invalidArgument = await waitForEvent(
    "invalidArgument",
    EVENT_TIMEOUT_MS,
  );

  assert(
    invalidArgument.payload.code === "E_INVALID_ARGUMENT",
    "an empty webClientId is not rejected with E_INVALID_ARGUMENT",
  );

  await waitForEvent("signedOut", EVENT_TIMEOUT_MS);
  await waitForEvent("signInStarted", EVENT_TIMEOUT_MS);

  if (platform === "android") {
    // The emulator has no Google account, so Credential Manager opens the
    // Google add account flow. Leaving it must reject with E_CANCELLED.
    await new Promise(resolve => setTimeout(resolve, 10000));

    const signIn = await waitForEvent("signIn", EVENT_TIMEOUT_MS, () => {
      run("adb", ["shell", "input", "keyevent", "KEYCODE_BACK"]);
    });

    assert(
      signIn.payload.code === "E_CANCELLED" ||
        signIn.payload.code === "E_NO_CREDENTIAL",
      `unexpected sign in rejection ${signIn.payload.code}`,
    );

    return;
  }

  // The app does not register the reversed client ID as a URL scheme, which
  // the library must report instead of letting Google Sign-In crash the app.
  const signIn = await waitForEvent("signIn", EVENT_TIMEOUT_MS);

  assert(
    signIn.payload.code === "E_INVALID_ARGUMENT" &&
      signIn.payload.message.includes("com.googleusercontent.apps.123-e2e"),
    `unexpected sign in rejection ${JSON.stringify(signIn.payload)}`,
  );
}

async function testAppleSignIn() {
  if (platform === "android") {
    const invalidArgument = await waitForEvent(
      "appleInvalidArgument",
      EVENT_TIMEOUT_MS,
    );

    assert(
      invalidArgument.payload.code === "E_INVALID_ARGUMENT",
      "Apple sign in without Android options is not rejected with E_INVALID_ARGUMENT",
    );
  }

  await waitForEvent("appleSignInStarted", EVENT_TIMEOUT_MS);

  // Android opens the Apple authorization page in an Auth Tab, or rejects
  // with E_UNSUPPORTED when the emulator browser has no Auth Tab. Leaving the
  // page must reject with E_CANCELLED. The iOS simulator has no Apple Account
  // and the app has no Sign in with Apple entitlement, so the system rejects.
  await new Promise(resolve => setTimeout(resolve, 10000));

  const signIn = await waitForEvent("appleSignIn", EVENT_TIMEOUT_MS, () => {
    if (platform === "android") {
      run("adb", ["shell", "input", "keyevent", "KEYCODE_BACK"]);
    }
  });

  const expectedCodes =
    platform === "android"
      ? ["E_CANCELLED", "E_UNSUPPORTED"]
      : ["E_SIGN_IN_FAILED", "E_CANCELLED"];

  assert(
    expectedCodes.includes(signIn.payload.code),
    `unexpected Apple sign in rejection ${JSON.stringify(signIn.payload)}`,
  );
}

const server = await startEventServer();
const logcatFile =
  platform === "android" ? createWriteStream("logcat.log") : null;
const logcat =
  platform === "android"
    ? spawn("adb", ["logcat", "-v", "threadtime"], {
        stdio: ["ignore", "pipe", "pipe"],
      })
    : null;
const logcatClosed = logcat
  ? new Promise(resolve => logcat.once("close", resolve))
  : null;

if (logcat) {
  logcat.on("error", error => {
    console.error(`Failed to capture logcat: ${error.message}`);
  });
  logcat.stdout.pipe(logcatFile, { end: false });
  logcat.stderr.pipe(logcatFile, { end: false });
}

let exitCode = 0;

try {
  launchApp();

  await waitForEvent("ready", FIRST_EVENT_TIMEOUT_MS);

  await testGoogleSignIn();
  await testAppleSignIn();

  console.log(`End-to-end test passed on ${platform}`);
} catch (error) {
  exitCode = 1;

  console.error(`End-to-end test failed on ${platform}: ${error.message}`);
  console.error(JSON.stringify(events, null, 2));

  if (platform === "android") {
    try {
      console.error(
        run("adb", [
          "logcat",
          "-d",
          "-t",
          "2000",
          "-v",
          "time",
          "*:W",
          "ReactNativeJS:V",
        ]),
      );
    } catch (diagnosticError) {
      console.error(`Failed to read logcat: ${diagnosticError.message}`);
    }
  }
} finally {
  if (logcat) {
    logcat.kill();
    await logcatClosed;
    await new Promise(resolve => logcatFile.end(resolve));
  }

  server.close();
}

process.exit(exitCode);

import GoogleSignIn
import UIKit
import XCTest

@testable import RNOAuthKit

final class GoogleAuthTests: XCTestCase {
  private var configurations: [GIDConfiguration] = []
  private var nonces: [String] = []
  private var completions: [(GoogleUser?, Error?) -> Void] = []
  private var signOutCount = 0

  private var resolved: [String: Any]?
  private var rejection: (code: String, message: String)?

  override func setUp() {
    super.setUp()

    configurations = []
    nonces = []
    completions = []
    signOutCount = 0
    resolved = nil
    rejection = nil
  }

  private func createGoogleAuth() -> GoogleAuth {
    return GoogleAuth(
      googleSignIn: { configuration, _, nonce, completion in
        self.configurations.append(configuration)
        self.nonces.append(nonce)
        self.completions.append(completion)
      },
      googleSignOut: {
        self.signOutCount += 1
      },
      urlSchemes: ["com.googleusercontent.apps.ios-client-id"]
    )
  }

  private func signIn(
    _ google: GoogleAuth,
    webClientId: String = "web-client-id",
    iosClientId: String? = "ios-client-id.apps.googleusercontent.com",
    nonce: String? = nil,
    presentingViewController: UIViewController? = UIViewController()
  ) {
    google.signIn(
      webClientId: webClientId,
      iosClientId: iosClientId,
      nonce: nonce,
      presentingViewController: presentingViewController,
      resolve: { result in
        self.resolved = result
      },
      reject: { code, message in
        self.rejection = (code, message)
      }
    )
  }

  func testConfiguresGoogleSignInWithTheClientIdsAndTheGivenNonce() {
    signIn(createGoogleAuth(), webClientId: " web-client-id ", nonce: "server-nonce")

    XCTAssertEqual(configurations.first?.clientID, "ios-client-id.apps.googleusercontent.com")
    XCTAssertEqual(configurations.first?.serverClientID, "web-client-id")
    XCTAssertEqual(nonces, ["server-nonce"])
  }

  func testGeneratesAUrlSafeNonceWhenNoneIsGiven() {
    signIn(createGoogleAuth())

    let nonce = nonces.first ?? ""

    XCTAssertEqual(nonce.count, 43)
    XCTAssertNil(nonce.rangeOfCharacter(from: CharacterSet(charactersIn: "+/=")))
    XCTAssertNotEqual(GoogleAuth.createNonce(), GoogleAuth.createNonce())
  }

  func testResolvesTheGoogleUserAndTheNonce() {
    signIn(createGoogleAuth(), nonce: "nonce")

    completions.first?(
      GoogleUser(
        idToken: "id-token",
        email: "ada@example.com",
        name: "Ada Lovelace",
        givenName: "Ada",
        familyName: "Lovelace",
        photoUrl: nil
      ),
      nil
    )

    XCTAssertEqual(resolved?["idToken"] as? String, "id-token")
    XCTAssertEqual(resolved?["nonce"] as? String, "nonce")
    XCTAssertEqual(resolved?["email"] as? String, "ada@example.com")
    XCTAssertEqual(resolved?["name"] as? String, "Ada Lovelace")
    XCTAssertEqual(resolved?["givenName"] as? String, "Ada")
    XCTAssertEqual(resolved?["familyName"] as? String, "Lovelace")
    XCTAssertTrue(resolved?["photoUrl"] is NSNull)
  }

  func testRejectsAnEmptyWebClientId() {
    signIn(createGoogleAuth(), webClientId: " ")

    XCTAssertEqual(rejection?.code, "E_INVALID_ARGUMENT")
    XCTAssertTrue(configurations.isEmpty)
  }

  func testRejectsAMissingIosClientId() {
    signIn(createGoogleAuth(), iosClientId: nil)

    XCTAssertEqual(rejection?.code, "E_INVALID_ARGUMENT")
    XCTAssertTrue(configurations.isEmpty)
  }

  func testRejectsAnIosClientIdWhoseUrlSchemeIsNotRegistered() {
    signIn(createGoogleAuth(), iosClientId: "other-client-id.apps.googleusercontent.com")

    XCTAssertEqual(rejection?.code, "E_INVALID_ARGUMENT")
    XCTAssertEqual(
      rejection?.message,
      "Add com.googleusercontent.apps.other-client-id to CFBundleURLSchemes in Info.plist"
    )
    XCTAssertTrue(configurations.isEmpty)
  }

  func testRejectsWhenThereIsNoViewControllerToPresentFrom() {
    signIn(createGoogleAuth(), presentingViewController: nil)

    XCTAssertEqual(rejection?.code, "E_NO_UI")
    XCTAssertTrue(configurations.isEmpty)
  }

  func testRejectsASecondSignInWhileOneIsInProgress() {
    let google = createGoogleAuth()

    signIn(google)
    signIn(google)

    XCTAssertEqual(rejection?.code, "E_IN_PROGRESS")
    XCTAssertEqual(configurations.count, 1)

    completions.first?(nil, NSError(domain: kGIDSignInErrorDomain, code: GIDSignInError.canceled.rawValue))
    signIn(google)

    XCTAssertEqual(configurations.count, 2)
  }

  func testRejectsWithECancelledWhenTheUserCancels() {
    signIn(createGoogleAuth())

    completions.first?(nil, NSError(domain: kGIDSignInErrorDomain, code: GIDSignInError.canceled.rawValue))

    XCTAssertEqual(rejection?.code, "E_CANCELLED")
  }

  func testRejectsWithTheGoogleMessageWhenSignInFails() {
    signIn(createGoogleAuth())

    completions.first?(
      nil,
      NSError(
        domain: kGIDSignInErrorDomain,
        code: GIDSignInError.unknown.rawValue,
        userInfo: [NSLocalizedDescriptionKey: "invalid client"]
      )
    )

    XCTAssertEqual(rejection?.code, "E_SIGN_IN_FAILED")
    XCTAssertEqual(rejection?.message, "invalid client")
  }

  func testRejectsWithEInvalidCredentialWhenGoogleReturnsNoIdToken() {
    signIn(createGoogleAuth())

    completions.first?(nil, nil)

    XCTAssertEqual(rejection?.code, "E_INVALID_CREDENTIAL")
  }

  func testSignsOutFromGoogle() {
    createGoogleAuth().signOut()

    XCTAssertEqual(signOutCount, 1)
  }
}

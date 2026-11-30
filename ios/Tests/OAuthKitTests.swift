import GoogleSignIn
import UIKit
import XCTest

@testable import RNOAuthKit

final class OAuthKitTests: XCTestCase {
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

  private func createOAuthKit() -> OAuthKit {
    return OAuthKit(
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
    _ oauthKit: OAuthKit,
    webClientId: String = "web-client-id",
    iosClientId: String? = "ios-client-id.apps.googleusercontent.com",
    nonce: String? = nil,
    presentingViewController: UIViewController? = UIViewController()
  ) {
    oauthKit.signInWithGoogle(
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
    signIn(createOAuthKit(), webClientId: " web-client-id ", nonce: "server-nonce")

    XCTAssertEqual(configurations.first?.clientID, "ios-client-id.apps.googleusercontent.com")
    XCTAssertEqual(configurations.first?.serverClientID, "web-client-id")
    XCTAssertEqual(nonces, ["server-nonce"])
  }

  func testGeneratesAUrlSafeNonceWhenNoneIsGiven() {
    signIn(createOAuthKit())

    let nonce = nonces.first ?? ""

    XCTAssertEqual(nonce.count, 43)
    XCTAssertNil(nonce.rangeOfCharacter(from: CharacterSet(charactersIn: "+/=")))
    XCTAssertNotEqual(OAuthKit.createNonce(), OAuthKit.createNonce())
  }

  func testResolvesTheGoogleUserAndTheNonce() {
    signIn(createOAuthKit(), nonce: "nonce")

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
    signIn(createOAuthKit(), webClientId: " ")

    XCTAssertEqual(rejection?.code, "E_INVALID_ARGUMENT")
    XCTAssertTrue(configurations.isEmpty)
  }

  func testRejectsAMissingIosClientId() {
    signIn(createOAuthKit(), iosClientId: nil)

    XCTAssertEqual(rejection?.code, "E_INVALID_ARGUMENT")
    XCTAssertTrue(configurations.isEmpty)
  }

  func testRejectsAnIosClientIdWhoseUrlSchemeIsNotRegistered() {
    signIn(createOAuthKit(), iosClientId: "other-client-id.apps.googleusercontent.com")

    XCTAssertEqual(rejection?.code, "E_INVALID_ARGUMENT")
    XCTAssertEqual(
      rejection?.message,
      "Add com.googleusercontent.apps.other-client-id to CFBundleURLSchemes in Info.plist"
    )
    XCTAssertTrue(configurations.isEmpty)
  }

  func testRejectsWhenThereIsNoViewControllerToPresentFrom() {
    signIn(createOAuthKit(), presentingViewController: nil)

    XCTAssertEqual(rejection?.code, "E_NO_UI")
    XCTAssertTrue(configurations.isEmpty)
  }

  func testRejectsASecondSignInWhileOneIsInProgress() {
    let oauthKit = createOAuthKit()

    signIn(oauthKit)
    signIn(oauthKit)

    XCTAssertEqual(rejection?.code, "E_IN_PROGRESS")
    XCTAssertEqual(configurations.count, 1)

    completions.first?(nil, NSError(domain: kGIDSignInErrorDomain, code: GIDSignInError.canceled.rawValue))
    signIn(oauthKit)

    XCTAssertEqual(configurations.count, 2)
  }

  func testRejectsWithECancelledWhenTheUserCancels() {
    signIn(createOAuthKit())

    completions.first?(nil, NSError(domain: kGIDSignInErrorDomain, code: GIDSignInError.canceled.rawValue))

    XCTAssertEqual(rejection?.code, "E_CANCELLED")
  }

  func testRejectsWithTheGoogleMessageWhenSignInFails() {
    signIn(createOAuthKit())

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

  func testSignsOutFromGoogle() {
    createOAuthKit().signOutFromGoogle()

    XCTAssertEqual(signOutCount, 1)
  }
}

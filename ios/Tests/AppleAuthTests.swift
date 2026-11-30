import AuthenticationServices
import UIKit
import XCTest

@testable import RNOAuthKit

final class AppleAuthTests: XCTestCase {
  private var requests: [ASAuthorizationAppleIDRequest] = []
  private var apple: AppleAuth!

  private var resolved: [String: Any]?
  private var rejection: (code: String, message: String)?

  override func setUp() {
    super.setUp()

    requests = []
    resolved = nil
    rejection = nil

    apple = AppleAuth(performAuthorization: { request, _ in
      self.requests.append(request)
    })
  }

  private func signIn(nonce: String? = nil, presentationAnchor: UIWindow? = UIWindow()) {
    apple.signIn(
      nonce: nonce,
      presentationAnchor: presentationAnchor,
      resolve: { result in
        self.resolved = result
      },
      reject: { code, message in
        self.rejection = (code, message)
      }
    )
  }

  private func createCredential(idToken: Data? = Data("id-token".utf8)) -> AppleCredential {
    return AppleCredential(
      user: "001234.abcd",
      idToken: idToken,
      authorizationCode: Data("code".utf8),
      email: "ada@privaterelay.appleid.com",
      givenName: "Ada",
      familyName: nil
    )
  }

  func testRequestsTheNameAndEmailWithTheGivenNonce() {
    signIn(nonce: "server-nonce")

    XCTAssertEqual(requests.first?.nonce, "server-nonce")
    XCTAssertEqual(requests.first?.requestedScopes, [.fullName, .email])
  }

  func testGeneratesANonceWhenNoneIsGiven() {
    signIn()

    XCTAssertEqual(requests.first?.nonce?.count, 43)
  }

  func testResolvesTheAppleCredentialAndTheNonce() {
    signIn(nonce: "nonce")

    apple.finish(credential: createCredential(), error: nil)

    XCTAssertEqual(resolved?["idToken"] as? String, "id-token")
    XCTAssertEqual(resolved?["authorizationCode"] as? String, "code")
    XCTAssertEqual(resolved?["nonce"] as? String, "nonce")
    XCTAssertEqual(resolved?["user"] as? String, "001234.abcd")
    XCTAssertEqual(resolved?["email"] as? String, "ada@privaterelay.appleid.com")
    XCTAssertEqual(resolved?["givenName"] as? String, "Ada")
    XCTAssertTrue(resolved?["familyName"] is NSNull)
    XCTAssertTrue(resolved?["codeVerifier"] is NSNull)
  }

  func testRejectsACredentialWithoutIdToken() {
    signIn()

    apple.finish(credential: createCredential(idToken: nil), error: nil)

    XCTAssertEqual(rejection?.code, "E_INVALID_CREDENTIAL")
  }

  func testRejectsWithECancelledWhenTheUserCancels() {
    signIn()

    apple.finish(credential: nil, error: ASAuthorizationError(.canceled))

    XCTAssertEqual(rejection?.code, "E_CANCELLED")
  }

  func testRejectsWithTheAppleMessageWhenSignInFails() {
    signIn()

    apple.finish(
      credential: nil,
      error: NSError(
        domain: ASAuthorizationError.errorDomain,
        code: ASAuthorizationError.failed.rawValue,
        userInfo: [NSLocalizedDescriptionKey: "failed"]
      )
    )

    XCTAssertEqual(rejection?.code, "E_SIGN_IN_FAILED")
    XCTAssertEqual(rejection?.message, "failed")
  }

  func testRejectsWhenThereIsNoWindowToPresentFrom() {
    signIn(presentationAnchor: nil)

    XCTAssertEqual(rejection?.code, "E_NO_UI")
    XCTAssertTrue(requests.isEmpty)
  }

  func testRejectsASecondSignInWhileOneIsInProgress() {
    signIn()
    signIn()

    XCTAssertEqual(rejection?.code, "E_IN_PROGRESS")
    XCTAssertEqual(requests.count, 1)

    apple.finish(credential: nil, error: ASAuthorizationError(.canceled))
    signIn()

    XCTAssertEqual(requests.count, 2)
  }

  func testReadsTheEmailFromTheIdTokenWhenAppleSendsNoEmail() {
    let payload = Data(#"{"sub":"001234.abcd","email":"ada@privaterelay.appleid.com"}"#.utf8).base64EncodedString()
      .replacingOccurrences(of: "=", with: "")
    let idToken = "eyJhbGciOiJSUzI1NiJ9.\(payload).c2lnbmF0dXJl"

    signIn()

    apple.finish(
      credential: AppleCredential(
        user: "001234.abcd",
        idToken: Data(idToken.utf8),
        authorizationCode: Data("code".utf8),
        email: nil,
        givenName: nil,
        familyName: nil
      ),
      error: nil
    )

    XCTAssertEqual(resolved?["email"] as? String, "ada@privaterelay.appleid.com")
  }
}

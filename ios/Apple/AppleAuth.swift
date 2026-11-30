import AuthenticationServices
import Foundation
import UIKit

struct AppleCredential {
  let user: String
  let idToken: Data?
  let authorizationCode: Data?
  let email: String?
  let givenName: String?
  let familyName: String?
}

@objcMembers
public final class AppleAuth: NSObject, ASAuthorizationControllerDelegate,
  ASAuthorizationControllerPresentationContextProviding
{
  typealias AuthorizationHandler = (ASAuthorizationAppleIDRequest, AppleAuth) -> Void

  private let performAuthorization: AuthorizationHandler

  private var presentationAnchor: UIWindow?
  private var completion: ((AppleCredential?, Error?) -> Void)?

  public override convenience init() {
    self.init(performAuthorization: { request, delegate in
      let controller = ASAuthorizationController(authorizationRequests: [request])

      controller.delegate = delegate
      controller.presentationContextProvider = delegate
      controller.performRequests()
    })
  }

  init(performAuthorization: @escaping AuthorizationHandler) {
    self.performAuthorization = performAuthorization
  }

  @objc(signInWithNonce:presentationAnchor:resolve:reject:)
  public func signIn(
    nonce: String?,
    presentationAnchor: UIWindow?,
    resolve: @escaping ([String: Any]) -> Void,
    reject: @escaping (String, String) -> Void
  ) {
    guard let presentationAnchor else {
      reject(OAuthKitError.noUI, "Apple sign in needs a key window")

      return
    }

    if completion != nil {
      reject(OAuthKitError.inProgress, "Apple sign in is already in progress")

      return
    }

    let nonce = nonce ?? RandomString.create()

    let request = ASAuthorizationAppleIDProvider().createRequest()
    request.requestedScopes = [.fullName, .email]
    request.nonce = nonce

    self.presentationAnchor = presentationAnchor

    completion = { credential, error in
      self.presentationAnchor = nil
      self.completion = nil

      if let credential {
        Self.resolveCredential(credential, nonce: nonce, resolve: resolve, reject: reject)

        return
      }

      let nsError = error as NSError?

      if nsError?.domain == ASAuthorizationError.errorDomain && nsError?.code == ASAuthorizationError.canceled.rawValue
      {
        reject(OAuthKitError.cancelled, "Apple sign in was cancelled")

        return
      }

      reject(OAuthKitError.signInFailed, error?.localizedDescription ?? "Apple sign in failed")
    }

    performAuthorization(request, self)
  }

  func finish(credential: AppleCredential?, error: Error?) {
    completion?(credential, error)
  }

  public func authorizationController(
    controller: ASAuthorizationController,
    didCompleteWithAuthorization authorization: ASAuthorization
  ) {
    guard let credential = authorization.credential as? ASAuthorizationAppleIDCredential else {
      finish(credential: nil, error: nil)

      return
    }

    finish(
      credential: AppleCredential(
        user: credential.user,
        idToken: credential.identityToken,
        authorizationCode: credential.authorizationCode,
        email: credential.email,
        givenName: credential.fullName?.givenName,
        familyName: credential.fullName?.familyName
      ),
      error: nil
    )
  }

  public func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: Error) {
    finish(credential: nil, error: error)
  }

  public func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
    return presentationAnchor ?? ASPresentationAnchor()
  }

  private static func resolveCredential(
    _ credential: AppleCredential,
    nonce: String,
    resolve: ([String: Any]) -> Void,
    reject: (String, String) -> Void
  ) {
    guard
      let idToken = credential.idToken.flatMap({ String(data: $0, encoding: .utf8) }),
      let authorizationCode = credential.authorizationCode.flatMap({ String(data: $0, encoding: .utf8) })
    else {
      reject(OAuthKitError.invalidCredential, "Apple returned no ID token or authorization code")

      return
    }

    resolve([
      "idToken": idToken,
      "authorizationCode": authorizationCode,
      "nonce": nonce,
      "user": credential.user,
      "email": credential.email ?? emailClaim(of: idToken) ?? NSNull(),
      "givenName": credential.givenName ?? NSNull(),
      "familyName": credential.familyName ?? NSNull(),
      "codeVerifier": NSNull(),
    ])
  }

  static func emailClaim(of idToken: String) -> String? {
    let parts = idToken.split(separator: ".")

    guard parts.count == 3 else {
      return nil
    }

    var payload = parts[1].replacingOccurrences(of: "-", with: "+").replacingOccurrences(of: "_", with: "/")
    payload += String(repeating: "=", count: (4 - payload.count % 4) % 4)

    guard
      let data = Data(base64Encoded: payload),
      let claims = try? JSONSerialization.jsonObject(with: data) as? [String: Any]
    else {
      return nil
    }

    return claims["email"] as? String
  }
}

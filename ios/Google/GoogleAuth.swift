import Foundation
import GoogleSignIn
import Security
import UIKit

struct GoogleUser {
  let idToken: String
  let email: String
  let name: String?
  let givenName: String?
  let familyName: String?
  let photoUrl: String?
}

@objcMembers
public final class GoogleAuth: NSObject {
  typealias GoogleSignInHandler = (
    GIDConfiguration, UIViewController, String, @escaping (GoogleUser?, Error?) -> Void
  ) -> Void

  private let googleSignIn: GoogleSignInHandler
  private let googleSignOut: () -> Void
  private let urlSchemes: [String]

  private var isSigningIn = false

  public override convenience init() {
    self.init(
      googleSignIn: { configuration, viewController, nonce, completion in
        GIDSignIn.sharedInstance.configuration = configuration
        GIDSignIn.sharedInstance.signIn(
          withPresenting: viewController,
          hint: nil,
          additionalScopes: nil,
          nonce: nonce
        ) { result, error in
          guard let user = result?.user, let idToken = user.idToken?.tokenString else {
            completion(nil, error)

            return
          }

          completion(
            GoogleUser(
              idToken: idToken,
              email: user.profile?.email ?? "",
              name: user.profile?.name,
              givenName: user.profile?.givenName,
              familyName: user.profile?.familyName,
              photoUrl: user.profile?.imageURL(withDimension: 320)?.absoluteString
            ),
            nil
          )
        }
      },
      googleSignOut: {
        GIDSignIn.sharedInstance.signOut()
      },
      urlSchemes: Self.bundleURLSchemes()
    )
  }

  init(googleSignIn: @escaping GoogleSignInHandler, googleSignOut: @escaping () -> Void, urlSchemes: [String]) {
    self.googleSignIn = googleSignIn
    self.googleSignOut = googleSignOut
    self.urlSchemes = urlSchemes
  }

  @objc(signInWithWebClientId:iosClientId:nonce:presentingViewController:resolve:reject:)
  public func signIn(
    webClientId: String,
    iosClientId: String?,
    nonce: String?,
    presentingViewController: UIViewController?,
    resolve: @escaping ([String: Any]) -> Void,
    reject: @escaping (String, String) -> Void
  ) {
    let webClientId = webClientId.trimmingCharacters(in: .whitespaces)
    let iosClientId = iosClientId?.trimmingCharacters(in: .whitespaces) ?? ""

    if webClientId.isEmpty {
      reject(OAuthKitError.invalidArgument, "webClientId is required")

      return
    }

    if iosClientId.isEmpty {
      reject(OAuthKitError.invalidArgument, "iosClientId is required on iOS")

      return
    }

    let reversedClientId = iosClientId.split(separator: ".").reversed().joined(separator: ".")

    if !urlSchemes.contains(reversedClientId) {
      reject(OAuthKitError.invalidArgument, "Add \(reversedClientId) to CFBundleURLSchemes in Info.plist")

      return
    }

    guard let presentingViewController else {
      reject(OAuthKitError.noUI, "Google sign in needs a presented view controller")

      return
    }

    if isSigningIn {
      reject(OAuthKitError.inProgress, "Google sign in is already in progress")

      return
    }

    let nonce = nonce ?? Self.createNonce()
    let configuration = GIDConfiguration(clientID: iosClientId, serverClientID: webClientId)

    isSigningIn = true

    googleSignIn(configuration, presentingViewController, nonce) { user, error in
      self.isSigningIn = false

      if let user {
        resolve([
          "idToken": user.idToken,
          "nonce": nonce,
          "email": user.email,
          "name": user.name ?? NSNull(),
          "givenName": user.givenName ?? NSNull(),
          "familyName": user.familyName ?? NSNull(),
          "photoUrl": user.photoUrl ?? NSNull(),
        ])

        return
      }

      guard let error = error as NSError? else {
        reject(OAuthKitError.invalidCredential, "Google returned no ID token")

        return
      }

      if error.domain == kGIDSignInErrorDomain && error.code == GIDSignInError.canceled.rawValue {
        reject(OAuthKitError.cancelled, "Google sign in was cancelled")

        return
      }

      reject(OAuthKitError.signInFailed, error.localizedDescription)
    }
  }

  public func signOut() {
    googleSignOut()
  }

  static func bundleURLSchemes() -> [String] {
    let urlTypes = Bundle.main.object(forInfoDictionaryKey: "CFBundleURLTypes") as? [[String: Any]] ?? []

    return urlTypes.flatMap { urlType in
      urlType["CFBundleURLSchemes"] as? [String] ?? []
    }
  }

  static func createNonce() -> String {
    var bytes = [UInt8](repeating: 0, count: 32)

    _ = SecRandomCopyBytes(kSecRandomDefault, bytes.count, &bytes)

    return Data(bytes).base64EncodedString()
      .replacingOccurrences(of: "+", with: "-")
      .replacingOccurrences(of: "/", with: "_")
      .replacingOccurrences(of: "=", with: "")
  }
}

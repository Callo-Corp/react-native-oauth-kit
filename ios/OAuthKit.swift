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
public final class OAuthKit: NSObject {
  public static let errorInvalidArgument = "E_INVALID_ARGUMENT"
  public static let errorInProgress = "E_IN_PROGRESS"
  public static let errorCancelled = "E_CANCELLED"
  public static let errorNoUI = "E_NO_UI"
  public static let errorSignInFailed = "E_SIGN_IN_FAILED"

  typealias GoogleSignInHandler = (
    GIDConfiguration, UIViewController, String, @escaping (GoogleUser?, Error?) -> Void
  ) -> Void

  private let googleSignIn: GoogleSignInHandler
  private let googleSignOut: () -> Void
  private let urlSchemes: [String]

  private var isSigningInWithGoogle = false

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

  @objc(signInWithGoogleWithWebClientId:iosClientId:nonce:presentingViewController:resolve:reject:)
  public func signInWithGoogle(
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
      reject(Self.errorInvalidArgument, "webClientId is required")

      return
    }

    if iosClientId.isEmpty {
      reject(Self.errorInvalidArgument, "iosClientId is required on iOS")

      return
    }

    let reversedClientId = iosClientId.split(separator: ".").reversed().joined(separator: ".")

    if !urlSchemes.contains(reversedClientId) {
      reject(Self.errorInvalidArgument, "Add \(reversedClientId) to CFBundleURLSchemes in Info.plist")

      return
    }

    guard let presentingViewController else {
      reject(Self.errorNoUI, "Google sign in needs a presented view controller")

      return
    }

    if isSigningInWithGoogle {
      reject(Self.errorInProgress, "Google sign in is already in progress")

      return
    }

    let nonce = nonce ?? Self.createNonce()
    let configuration = GIDConfiguration(clientID: iosClientId, serverClientID: webClientId)

    isSigningInWithGoogle = true

    googleSignIn(configuration, presentingViewController, nonce) { user, error in
      self.isSigningInWithGoogle = false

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

      let nsError = error as NSError?

      if nsError?.domain == kGIDSignInErrorDomain && nsError?.code == GIDSignInError.canceled.rawValue {
        reject(Self.errorCancelled, "Google sign in was cancelled")

        return
      }

      reject(Self.errorSignInFailed, error?.localizedDescription ?? "Google sign in failed")
    }
  }

  public func signOutFromGoogle() {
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

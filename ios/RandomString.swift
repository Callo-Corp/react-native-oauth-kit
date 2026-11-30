import Foundation
import Security

@objcMembers
public final class RandomString: NSObject {
  public static func create() -> String {
    var bytes = [UInt8](repeating: 0, count: 32)

    _ = SecRandomCopyBytes(kSecRandomDefault, bytes.count, &bytes)

    return Data(bytes).base64EncodedString()
      .replacingOccurrences(of: "+", with: "-")
      .replacingOccurrences(of: "/", with: "_")
      .replacingOccurrences(of: "=", with: "")
  }
}

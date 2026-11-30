require "json"

package = JSON.parse(File.read(File.join(__dir__, "package.json")))

Pod::Spec.new do |s|
  s.name = "react-native-oauth-kit"
  s.version = package["version"]
  s.summary = package["description"]
  s.homepage = package["homepage"]
  s.license = package["license"]
  s.authors = package["author"]

  s.platforms = { :ios => min_ios_version_supported }
  s.source = { :git => package["repository"]["url"], :tag => "v#{s.version}" }

  s.source_files = "ios/*.{h,mm,swift}", "ios/Google/*.swift", "ios/Apple/*.swift"
  s.private_header_files = "ios/*.h"
  s.swift_version = "5.0"
  s.frameworks = "AuthenticationServices"
  s.dependency "GoogleSignIn", "~> 10.1"

  install_modules_dependencies(s)
end

#import "RCTOAuthKit.h"

#import <AuthenticationServices/AuthenticationServices.h>
#import <React/RCTUtils.h>

#if __has_include(<react_native_oauth_kit/react_native_oauth_kit-Swift.h>)
#import <react_native_oauth_kit/react_native_oauth_kit-Swift.h>
#else
#import "react_native_oauth_kit-Swift.h"
#endif

@implementation RCTOAuthKit {
  GoogleAuth *_google;
  AppleAuth *_apple;
}

+ (NSString *)moduleName {
  return @"NativeOAuthKit";
}

+ (BOOL)requiresMainQueueSetup {
  return YES;
}

- (instancetype)init {
  if (self = [super init]) {
    _google = [GoogleAuth new];
    _apple = [AppleAuth new];
  }

  return self;
}

- (dispatch_queue_t)methodQueue {
  return dispatch_get_main_queue();
}

- (std::shared_ptr<facebook::react::TurboModule>)getTurboModule:
    (const facebook::react::ObjCTurboModule::InitParams &)params {
  return std::make_shared<facebook::react::NativeOAuthKitSpecJSI>(params);
}

- (void)signInWithGoogle:(JS::NativeOAuthKit::GoogleSignInOptions &)options
                 resolve:(RCTPromiseResolveBlock)resolve
                  reject:(RCTPromiseRejectBlock)reject {
  [_google signInWithWebClientId:options.webClientId()
      iosClientId:options.iosClientId()
      nonce:options.nonce()
      presentingViewController:RCTPresentedViewController()
      resolve:^(NSDictionary<NSString *, id> *result) {
        resolve(result);
      }
      reject:^(NSString *code, NSString *message) {
        reject(code, message, nil);
      }];
}

- (void)signOutFromGoogle:(RCTPromiseResolveBlock)resolve reject:(RCTPromiseRejectBlock)reject {
  [_google signOut];

  resolve(nil);
}

- (void)signInWithApple:(JS::NativeOAuthKit::AppleSignInOptions &)options
                resolve:(RCTPromiseResolveBlock)resolve
                 reject:(RCTPromiseRejectBlock)reject {
  [_apple signInWithNonce:options.nonce()
      presentationAnchor:RCTKeyWindow()
      resolve:^(NSDictionary<NSString *, id> *result) {
        resolve(result);
      }
      reject:^(NSString *code, NSString *message) {
        reject(code, message, nil);
      }];
}

- (NSString *)createRandomString {
  return [RandomString create];
}

@end

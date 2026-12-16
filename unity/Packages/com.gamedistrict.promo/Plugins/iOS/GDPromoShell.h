// iOS shell for the KMP core (ADR-0009): full-screen container, App Store sheet and lifecycle.
// Objective-C, so Unity games need no Swift runtime (iOS 12.0, NFR-10). Main thread only.
#import <UIKit/UIKit.h>

#if __has_include(<GDPromoCore/GDPromoCore.h>)
#import <GDPromoCore/GDPromoCore.h>

NS_ASSUME_NONNULL_BEGIN

@interface GDPromoShell : NSObject <GDPRenderer, GDPStoreOpener>

/// Creates the core with this shell as its renderer and store opener, and starts lifecycle tracking.
- (GDPCore*)makeCore;

@end

NS_ASSUME_NONNULL_END

#endif

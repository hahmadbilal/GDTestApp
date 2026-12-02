#import <UIKit/UIKit.h>
#import <StoreKit/StoreKit.h>

extern "C" UIViewController* UnityGetGLViewController(void);
extern "C" void UnitySendMessage(const char* obj, const char* method, const char* msg);

static const int GDStoreFailed = 0;
static const int GDStoreExternal = 1;
static const int GDStoreSheet = 2;

static NSString* GDString(const char* value)
{
    return value ? [NSString stringWithUTF8String:value] : nil;
}

static BOOL GDOpenExternal(NSURL* url)
{
    if (url == nil) return NO;
    [[UIApplication sharedApplication] openURL:url options:@{} completionHandler:nil];
    return YES;
}

@interface GDPromoStoreDelegate : NSObject <SKStoreProductViewControllerDelegate>
@property (nonatomic, copy) NSString* callbackObject;
@property (nonatomic, strong) NSURL* fallbackUrl;
@property (nonatomic, assign) BOOL presented;
@property (nonatomic, assign) BOOL loadFailed;
@property (nonatomic, assign) BOOL finished;
- (void)finish:(SKStoreProductViewController*)controller openFallback:(BOOL)openFallback;
@end

// SKStoreProductViewController holds its delegate weakly.
static GDPromoStoreDelegate* sActiveDelegate;

@implementation GDPromoStoreDelegate

- (void)productViewControllerDidFinish:(SKStoreProductViewController*)controller
{
    [self finish:controller openFallback:NO];
}

- (void)finish:(SKStoreProductViewController*)controller openFallback:(BOOL)openFallback
{
    if (self.finished) return;
    self.finished = YES;
    NSURL* fallback = self.fallbackUrl;
    NSString* callback = self.callbackObject;
    [controller dismissViewControllerAnimated:YES completion:^{
        if (openFallback) GDOpenExternal(fallback);
        if (callback.length > 0) UnitySendMessage(callback.UTF8String, "OnStoreSheetClosed", "");
        if (sActiveDelegate == self) sActiveDelegate = nil;
    }];
}

@end

extern "C" int GDPromo_CanOpenScheme(const char* scheme)
{
    NSString* value = GDString(scheme);
    if (value.length == 0) return 0;
    NSURL* url = [NSURL URLWithString:[value stringByAppendingString:@"://"]];
    return url != nil && [[UIApplication sharedApplication] canOpenURL:url] ? 1 : 0;
}

extern "C" int GDPromo_OpenAppStore(long long appStoreId, const char* fallbackUrl, const char* callbackObject)
{
    NSString* fallbackString = GDString(fallbackUrl);
    NSURL* fallback = fallbackString.length > 0 ? [NSURL URLWithString:fallbackString] : nil;

    UIViewController* root = UnityGetGLViewController();
    if (appStoreId <= 0 || root == nil || root.presentedViewController != nil || sActiveDelegate != nil)
    {
        return GDOpenExternal(fallback) ? GDStoreExternal : GDStoreFailed;
    }

    GDPromoStoreDelegate* delegate = [GDPromoStoreDelegate new];
    delegate.callbackObject = GDString(callbackObject);
    delegate.fallbackUrl = fallback;
    sActiveDelegate = delegate;

    SKStoreProductViewController* controller = [SKStoreProductViewController new];
    controller.delegate = delegate;

    // The sheet is shown at once with a spinner; a failed load may arrive before or after it is on screen.
    [controller loadProductWithParameters:@{ SKStoreProductParameterITunesItemIdentifier: @(appStoreId) }
                          completionBlock:^(BOOL loaded, NSError* error) {
        dispatch_async(dispatch_get_main_queue(), ^{
            if (loaded) return;
            NSLog(@"[GDPromo] App Store sheet failed to load, opening the web page: %@", error.localizedDescription);
            delegate.loadFailed = YES;
            if (delegate.presented) [delegate finish:controller openFallback:YES];
        });
    }];

    [root presentViewController:controller animated:YES completion:^{
        delegate.presented = YES;
        if (delegate.loadFailed) [delegate finish:controller openFallback:YES];
    }];
    return GDStoreSheet;
}

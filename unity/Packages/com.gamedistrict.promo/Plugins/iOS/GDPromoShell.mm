// iOS shell for the KMP core (ADR-0009; design §7, §11). See GDPromoShell.h.
#import "GDPromoShell.h"

#if __has_include(<GDPromoCore/GDPromoCore.h>)
#import <StoreKit/StoreKit.h>
#import <QuartzCore/QuartzCore.h>

// --- Full-screen container (SRS FR-40–FR-44) ---

@interface GDPromoContainerController : UIViewController
@property (nonatomic, strong) UIImage* creative;
@property (nonatomic, copy) NSString* itemName;
@property (nonatomic, assign) NSTimeInterval closeDelay;
@property (nonatomic, copy) void (^onClose)(void);
@property (nonatomic, copy) void (^onInstall)(void);
@end

@implementation GDPromoContainerController {
    UIButton* _close;
    NSTimer* _timer;
    CFTimeInterval _shownAt;
}

- (instancetype)init
{
    if ((self = [super initWithNibName:nil bundle:nil])) {
        self.modalPresentationStyle = UIModalPresentationOverFullScreen; // Unity keeps rendering, no pause (FR-46)
        self.modalTransitionStyle = UIModalTransitionStyleCrossDissolve;
        self.modalPresentationCapturesStatusBarAppearance = YES; // hide the status bar over the game
    }
    return self;
}

- (void)viewDidLoad
{
    [super viewDidLoad];
    self.view.backgroundColor = UIColor.blackColor;
    UILayoutGuide* safe = self.view.safeAreaLayoutGuide;

    UIImageView* image = [[UIImageView alloc] initWithImage:self.creative];
    image.contentMode = UIViewContentModeScaleAspectFit; // whole creative, never stretched (FR-41)
    image.isAccessibilityElement = NO;
    image.translatesAutoresizingMaskIntoConstraints = NO;
    [self.view addSubview:image];

    _close = [UIButton buttonWithType:UIButtonTypeSystem];
    _close.translatesAutoresizingMaskIntoConstraints = NO;
    _close.tintColor = UIColor.whiteColor;
    _close.backgroundColor = [UIColor colorWithWhite:0 alpha:0.6];
    _close.layer.cornerRadius = 22;
    _close.titleLabel.font = [UIFont preferredFontForTextStyle:UIFontTextStyleHeadline];
    [_close addTarget:self action:@selector(closeTapped) forControlEvents:UIControlEventTouchUpInside];
    [self.view addSubview:_close];

    UIButton* install = [UIButton buttonWithType:UIButtonTypeSystem];
    install.translatesAutoresizingMaskIntoConstraints = NO;
    [install setTitle:@"Install" forState:UIControlStateNormal];
    install.accessibilityLabel = self.itemName.length > 0 ? [@"Install " stringByAppendingString:self.itemName] : @"Install";
    install.titleLabel.font = [UIFont preferredFontForTextStyle:UIFontTextStyleTitle3];
    install.titleLabel.adjustsFontForContentSizeCategory = YES;
    install.backgroundColor = UIColor.whiteColor;
    install.tintColor = UIColor.blackColor;
    install.layer.cornerRadius = 10;
    install.contentEdgeInsets = UIEdgeInsetsMake(10, 32, 10, 32);
    [install addTarget:self action:@selector(installTapped) forControlEvents:UIControlEventTouchUpInside];
    [self.view addSubview:install];

    [NSLayoutConstraint activateConstraints:@[
        [image.leadingAnchor constraintEqualToAnchor:self.view.leadingAnchor],
        [image.trailingAnchor constraintEqualToAnchor:self.view.trailingAnchor],
        [image.topAnchor constraintEqualToAnchor:self.view.topAnchor],
        [image.bottomAnchor constraintEqualToAnchor:self.view.bottomAnchor],
        // leading/trailing anchors move Close to the left in right-to-left locales (FR-38)
        [_close.trailingAnchor constraintEqualToAnchor:safe.trailingAnchor constant:-12],
        [_close.topAnchor constraintEqualToAnchor:safe.topAnchor constant:12],
        [_close.widthAnchor constraintEqualToConstant:44],
        [_close.heightAnchor constraintEqualToConstant:44],
        [install.centerXAnchor constraintEqualToAnchor:safe.centerXAnchor],
        [install.bottomAnchor constraintEqualToAnchor:safe.bottomAnchor constant:-24],
        [install.heightAnchor constraintGreaterThanOrEqualToConstant:44],
    ]];
}

- (void)viewDidAppear:(BOOL)animated
{
    [super viewDidAppear:animated];
    if (_shownAt == 0) _shownAt = CACurrentMediaTime();
    [self tick];
    if (_timer == nil) _timer = [NSTimer scheduledTimerWithTimeInterval:0.25 target:self selector:@selector(tick) userInfo:nil repeats:YES];
}

- (void)viewWillDisappear:(BOOL)animated
{
    [super viewWillDisappear:animated];
    if (self.isBeingDismissed) { [_timer invalidate]; _timer = nil; }
}

// Countdown, then Close (FR-43). The core also ignores Close before the delay.
- (void)tick
{
    NSTimeInterval left = self.closeDelay - (CACurrentMediaTime() - _shownAt);
    if (left > 0) {
        int seconds = (int)ceil(left);
        [_close setTitle:[NSString stringWithFormat:@"%d", seconds] forState:UIControlStateNormal];
        _close.accessibilityLabel = [NSString stringWithFormat:@"Close available in %d seconds", seconds];
    } else {
        [_close setTitle:@"✕" forState:UIControlStateNormal];
        _close.accessibilityLabel = @"Close";
        [_timer invalidate];
        _timer = nil;
    }
}

- (void)closeTapped { if (self.onClose) self.onClose(); }
- (void)installTapped { if (self.onInstall) self.onInstall(); }
- (BOOL)prefersStatusBarHidden { return YES; }
- (UIInterfaceOrientationMask)supportedInterfaceOrientations { return UIInterfaceOrientationMaskAll; }

@end

// --- Shell ---

@interface GDPromoShell () <SKStoreProductViewControllerDelegate>
- (nullable GDPCore*)core;
@end

@implementation GDPromoShell {
    __weak GDPCore* _core;
    GDPromoContainerController* _container;
    NSInteger _token;
    BOOL _decoding;
    id<GDPStoreDone> _storeDone;
    NSString* _storeFallback;
}

- (GDPCore*)makeCore
{
    GDPCore* core = [[GDPIos shared] createOpener:self];
    [core setRendererRenderer:self];
    _core = core;
    NSNotificationCenter* nc = NSNotificationCenter.defaultCenter;
    [nc addObserver:self selector:@selector(didEnterBackground) name:UIApplicationDidEnterBackgroundNotification object:nil];
    [nc addObserver:self selector:@selector(willEnterForeground) name:UIApplicationWillEnterForegroundNotification object:nil];
    return core;
}

- (void)dealloc { [NSNotificationCenter.defaultCenter removeObserver:self]; }

// Fires in scene-based apps too (design §7).
- (void)didEnterBackground { [_core onBackground]; }
- (void)willEnterForeground { [_core onForeground]; }

#pragma mark GDPRenderer

- (void)showPromoPromoJson:(NSString*)promoJson
{
    NSDictionary* p = [NSJSONSerialization JSONObjectWithData:[promoJson dataUsingEncoding:NSUTF8StringEncoding] options:0 error:nil];
    NSString* path = [p isKindOfClass:NSDictionary.class] ? p[@"creative_path"] : nil;
    if (![path isKindOfClass:NSString.class] || path.length == 0) { [_core promoShowFailedReason:@"missing_images"]; return; }
    NSString* name = [p[@"name"] isKindOfClass:NSString.class] ? p[@"name"] : @"";
    NSTimeInterval delay = [p[@"close_delay_ms"] isKindOfClass:NSNumber.class] ? [p[@"close_delay_ms"] doubleValue] / 1000.0 : 0;
    NSInteger token = ++_token;
    _decoding = YES;
    // Decode off the main thread so the frame is not blocked (NFR-05).
    dispatch_async(dispatch_get_global_queue(QOS_CLASS_USER_INITIATED, 0), ^{
        UIImage* image = [self decodedImageAtPath:path];
        dispatch_async(dispatch_get_main_queue(), ^{
            if (token != self->_token) return;
            self->_decoding = NO;
            if (image == nil) { [self->_core promoShowFailedReason:@"missing_images"]; return; }
            [self presentImage:image name:name delay:delay];
        });
    });
}

- (void)dismissPromoReason:(NSString*)reason
{
    GDPromoContainerController* container = _container;
    if (container != nil) {
        // Dismissing from the presenter also removes a store sheet shown on top of the container.
        UIViewController* presenter = container.presentingViewController;
        void (^finish)(void) = ^{
            if (self->_container == container) self->_container = nil;
            [self->_core promoDismissed];
            // A store sheet dismissed with the container never calls its delegate: end its request here,
            // or every later Install would skip the in-app sheet (FR-52).
            id<GDPStoreDone> pending = self->_storeDone;
            self->_storeDone = nil;
            self->_storeFallback = nil;
            [pending finishedOpened:NO];
        };
        if (presenter != nil) [presenter dismissViewControllerAnimated:YES completion:finish];
        else finish();
        return;
    }
    if (_decoding) { _token++; _decoding = NO; [_core promoDismissed]; } // nothing on screen yet
}

- (void)presentImage:(UIImage*)image name:(NSString*)name delay:(NSTimeInterval)delay
{
    UIViewController* top = [self topViewController];
    if (top == nil) { [_core promoShowFailedReason:@"present_blocked"]; return; }
    GDPromoContainerController* c = [GDPromoContainerController new];
    c.creative = image;
    c.itemName = name;
    c.closeDelay = delay;
    __weak GDPromoShell* weakSelf = self;
    c.onClose = ^{ [weakSelf.core closeRequestedSource:@"close"]; };
    c.onInstall = ^{ [weakSelf.core installTapped]; };
    _container = c;
    [top presentViewController:c animated:YES completion:^{ [self->_core promoShown]; }];
    // UIKit refuses a presentation (another one in progress, view not in a window) with only a log line
    // and no completion: tell the core, so the icon comes back.
    if (c.presentingViewController == nil) {
        if (_container == c) _container = nil;
        [_core promoShowFailedReason:@"present_blocked"];
    }
}

- (GDPCore*)core { return _core; }

- (UIImage*)decodedImageAtPath:(NSString*)path
{
    UIImage* image = [UIImage imageWithContentsOfFile:path];
    if (image == nil || image.size.width <= 0) return nil;
    if (@available(iOS 15.0, *)) {
        UIImage* prepared = [image imageByPreparingForDisplay];
        if (prepared != nil) return prepared;
    }
    UIGraphicsBeginImageContextWithOptions(image.size, YES, image.scale);
    [image drawAtPoint:CGPointZero];
    UIImage* drawn = UIGraphicsGetImageFromCurrentImageContext();
    UIGraphicsEndImageContext();
    return drawn ?: image;
}

- (UIViewController*)topViewController
{
    UIWindow* window = nil;
    if (@available(iOS 13.0, *)) {
        for (UIScene* scene in UIApplication.sharedApplication.connectedScenes) {
            if (scene.activationState != UISceneActivationStateForegroundActive || ![scene isKindOfClass:UIWindowScene.class]) continue;
            for (UIWindow* w in ((UIWindowScene*)scene).windows) if (w.isKeyWindow) { window = w; break; }
            if (window != nil) break;
        }
    }
#pragma clang diagnostic push
#pragma clang diagnostic ignored "-Wdeprecated-declarations"
    if (window == nil) window = UIApplication.sharedApplication.keyWindow;
#pragma clang diagnostic pop
    UIViewController* top = window.rootViewController;
    while (top.presentedViewController != nil && !top.presentedViewController.isBeingDismissed) top = top.presentedViewController;
    return top;
}

#pragma mark GDPStoreOpener (SRS FR-52, FR-53)

- (void)openStoreAppStoreId:(int64_t)appStoreId url:(NSString*)url done:(id<GDPStoreDone>)done
{
    UIViewController* host = _container ?: [self topViewController];
    if (appStoreId <= 0 || host == nil || _storeDone != nil) { [self openUrl:url done:done]; return; }
    _storeDone = done;
    _storeFallback = url;
    SKStoreProductViewController* sheet = [SKStoreProductViewController new];
    sheet.delegate = self;
    [host presentViewController:sheet animated:YES completion:nil];
    [sheet loadProductWithParameters:@{ SKStoreProductParameterITunesItemIdentifier: @(appStoreId) }
                     completionBlock:^(BOOL loaded, NSError* error) {
        if (loaded) return;
        [sheet dismissViewControllerAnimated:YES completion:^{ [self finishStoreWithUrlFallback:YES]; }];
    }];
}

// The promo stays open while the sheet is up; it closes after Done (FR-52).
- (void)productViewControllerDidFinish:(SKStoreProductViewController*)controller
{
    [controller dismissViewControllerAnimated:YES completion:^{ [self finishStoreWithUrlFallback:NO]; }];
}

- (void)finishStoreWithUrlFallback:(BOOL)fallback
{
    id<GDPStoreDone> done = _storeDone;
    NSString* url = _storeFallback;
    _storeDone = nil;
    _storeFallback = nil;
    if (done == nil) return;
    if (fallback) [self openUrl:url done:done];
    else [done finishedOpened:YES];
}

- (void)openUrl:(NSString*)url done:(id<GDPStoreDone>)done
{
    NSURL* u = url.length > 0 ? [NSURL URLWithString:url] : nil;
    if (u == nil) { [done finishedOpened:NO]; return; }
    [UIApplication.sharedApplication openURL:u options:@{} completionHandler:^(BOOL ok) { [done finishedOpened:ok]; }];
}

@end

#endif

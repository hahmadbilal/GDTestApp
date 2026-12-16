// Unity-less harness for the Unity iOS shell: links the plug-in's own GDPromoCoreBridge.mm and
// GDPromoShell.mm and calls the same C functions C# calls, with a stub UnitySendMessage that logs.
// Launch arguments: -auto taps the icon once it shows; -server <url> (default http://localhost:9000).
#import <UIKit/UIKit.h>

extern "C" int GDPromoCore_Start(const char*, const char*, const char*, const char*);
extern "C" void GDPromoCore_SetLevel(int);
extern "C" int GDPromoCore_IconTapped(void);
extern "C" const char* GDPromoCore_Version(void);

static UILabel* sStatus;
static UIButton* sIcon;
static BOOL sAuto, sTapped;
static NSString* sScenario;

// Finds a control of the SDK's container by its accessibility label prefix and fires it, as a tap would.
static void Press(NSString* labelPrefix)
{
    UIViewController* top = UIApplication.sharedApplication.connectedScenes.allObjects.count > 0
        ? ((UIWindowScene*)UIApplication.sharedApplication.connectedScenes.allObjects.firstObject).windows.firstObject.rootViewController : nil;
    while (top.presentedViewController) top = top.presentedViewController;
    for (UIView* v in top.view.subviews) {
        if ([v isKindOfClass:UIButton.class] && [v.accessibilityLabel hasPrefix:labelPrefix]) {
            NSLog(@"GDPromoHarness: press %@", v.accessibilityLabel);
            [(UIButton*)v sendActionsForControlEvents:UIControlEventTouchUpInside];
            return;
        }
    }
    NSLog(@"GDPromoHarness: no control %@", labelPrefix);
}

static void After(double seconds, dispatch_block_t block) { dispatch_after(dispatch_time(DISPATCH_TIME_NOW, (int64_t)(seconds * NSEC_PER_SEC)), dispatch_get_main_queue(), block); }

static void RunScenario(void)
{
    if ([sScenario isEqualToString:@"close"]) {
        After(1, ^{ Press(@"Close"); });           // during the countdown: ignored (FR-43)
        After(4, ^{ Press(@"Close"); });           // after it: closes
    } else if ([sScenario isEqualToString:@"install"]) {
        After(1, ^{ Press(@"Install"); });
    }
}

static void Tap(void)
{
    int ok = GDPromoCore_IconTapped();
    NSLog(@"GDPromoHarness: iconTapped -> %d", ok);
}

extern "C" void UnitySendMessage(const char* obj, const char* method, const char* msg)
{
    NSString* json = @(msg);
    NSLog(@"GDPromoHarness: %s.%s %@", obj, method, json);
    if ([json containsString:@"\"type\":\"state\""]) {
        BOOL visible = [json containsString:@"\"icon_visible\":true"];
        sIcon.enabled = visible;
        sStatus.text = visible ? @"icon visible" : @"icon hidden";
        if (sAuto && visible && !sTapped) { sTapped = YES; dispatch_after(dispatch_time(DISPATCH_TIME_NOW, NSEC_PER_SEC), dispatch_get_main_queue(), ^{ Tap(); }); }
    } else if ([json containsString:@"\"type\":\"opened\""]) { sStatus.text = @"promo open"; RunScenario(); }
    else if ([json containsString:@"\"type\":\"closed\""]) sStatus.text = @"promo closed";
}

@interface HarnessController : UIViewController
@end

@implementation HarnessController
- (void)viewDidLoad
{
    [super viewDidLoad];
    self.view.backgroundColor = UIColor.systemBackgroundColor;
    sStatus = [UILabel new];
    sStatus.text = @"loading…";
    sIcon = [UIButton buttonWithType:UIButtonTypeSystem];
    [sIcon setTitle:@"Promo icon" forState:UIControlStateNormal];
    sIcon.enabled = NO;
    [sIcon addTarget:self action:@selector(tap) forControlEvents:UIControlEventTouchUpInside];
    UIStackView* stack = [[UIStackView alloc] initWithArrangedSubviews:@[ sStatus, sIcon ]];
    stack.axis = UILayoutConstraintAxisVertical;
    stack.spacing = 20;
    stack.translatesAutoresizingMaskIntoConstraints = NO;
    [self.view addSubview:stack];
    [NSLayoutConstraint activateConstraints:@[
        [stack.centerXAnchor constraintEqualToAnchor:self.view.centerXAnchor],
        [stack.centerYAnchor constraintEqualToAnchor:self.view.centerYAnchor],
    ]];

    NSArray* args = NSProcessInfo.processInfo.arguments;
    sAuto = [args containsObject:@"-auto"];
    NSUInteger si = [args indexOfObject:@"-scenario"];
    sScenario = (si != NSNotFound && si + 1 < args.count) ? args[si + 1] : @"";
    NSUInteger i = [args indexOfObject:@"-server"];
    NSString* server = (i != NSNotFound && i + 1 < args.count) ? args[i + 1] : @"http://localhost:9000";
    NSString* options = @"{\"v\":1,\"type\":\"options\",\"host\":\"unity\",\"verbose\":true,"
        "\"promoted_games\":[{\"package\":\"com.example.game1\",\"ios_scheme\":\"gdgame1\"},"
        "{\"package\":\"com.example.game2\",\"ios_scheme\":\"gdgame2\"},{\"package\":\"com.example.game3\",\"ios_scheme\":\"gdgame3\"}]}";
    GDPromoCore_SetLevel(10);
    int ok = GDPromoCore_Start("host-key", server.UTF8String, options.UTF8String, "GDPromo");
    const char* version = GDPromoCore_Version();
    NSLog(@"GDPromoHarness: start %d version %s server %@", ok, version, server);
    free((void*)version);
}
- (void)tap { Tap(); }
@end

@interface SceneDelegate : UIResponder <UIWindowSceneDelegate>
@property (nonatomic, strong) UIWindow* window;
@end

@implementation SceneDelegate
- (void)scene:(UIScene*)scene willConnectToSession:(UISceneSession*)session options:(UISceneConnectionOptions*)options
{
    self.window = [[UIWindow alloc] initWithWindowScene:(UIWindowScene*)scene];
    self.window.rootViewController = [HarnessController new];
    [self.window makeKeyAndVisible];
}
@end

@interface AppDelegate : UIResponder <UIApplicationDelegate>
@end

@implementation AppDelegate
- (BOOL)application:(UIApplication*)app didFinishLaunchingWithOptions:(NSDictionary*)options { return YES; }
@end

int main(int argc, char* argv[])
{
    @autoreleasepool { return UIApplicationMain(argc, argv, nil, NSStringFromClass(AppDelegate.class)); }
}

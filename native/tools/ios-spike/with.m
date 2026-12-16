#import <UIKit/UIKit.h>
#import <GDPromoCore/GDPromoCore.h>
@interface L : NSObject <GDPListener> @end
@implementation L - (void)onStateChangedStateJson:(NSString *)stateJson { NSLog(@"%@", stateJson); } @end
int main(int argc, char *argv[]) { @autoreleasepool {
  NSLog(@"%@", [UIDevice currentDevice].systemVersion);
  GDPCore *core = [[GDPIos shared] create];
  [core setListenerListener:[L new]];
  [core setLevelLevel:3];
  BOOL ok = [core startAppKey:@"k" serverUrl:@"https://promo.example.com" playerId:nil host:@"native" promotedGamesJson:@"[]"];
  NSLog(@"%d %@ %@", ok, core.stateJson, core.playerId);
  [core stop];
  return 0; } }

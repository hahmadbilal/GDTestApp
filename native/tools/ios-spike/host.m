// Minimal non-Unity host: creates the core, starts it, and prints every state it publishes.
#import <Foundation/Foundation.h>
#import <GDPromoCore/GDPromoCore.h>
@interface L : NSObject <GDPListener> @end
@implementation L - (void)onStateChangedStateJson:(NSString *)stateJson { printf("STATE %s\n", stateJson.UTF8String); fflush(stdout); } @end
int main(int argc, char *argv[]) { @autoreleasepool {
  NSString *url = [NSString stringWithUTF8String:argv[1]];
  GDPCore *core = [[GDPIos shared] create];
  L *l = [L new];
  [core setListenerListener:l];
  [core setLevelLevel:3];
  BOOL ok = [core startAppKey:@"spike-key" serverUrl:url playerId:@"player-1" host:@"native" promotedGamesJson:@"[]"];
  printf("START %d player=%s version=%s\n", ok, core.playerId.UTF8String, GDPCore.companion.VERSION.UTF8String); fflush(stdout);
  [[NSRunLoop mainRunLoop] runUntilDate:[NSDate dateWithTimeIntervalSinceNow:4]];
  printf("FINAL %s\n", core.stateJson.UTF8String);
  [core stop];
  return 0; } }

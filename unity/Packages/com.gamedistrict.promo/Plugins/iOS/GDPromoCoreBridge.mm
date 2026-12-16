// Spike: C entry points Unity calls for the Kotlin Multiplatform core (GDPROMO_KMP backend).
// When GDPromoCore.xcframework is not staged, the same symbols exist as stubs so IL2CPP still links.
#import <Foundation/Foundation.h>
#include <string.h>
#include <stdlib.h>

extern "C" void UnitySendMessage(const char* obj, const char* method, const char* msg);

// Unity frees strings returned to C# with free(), so hand back malloc'd copies.
static const char* GDPCopy(NSString* value)
{
    const char* utf8 = (value ?: @"").UTF8String;
    char* out = (char*)malloc(strlen(utf8) + 1);
    strcpy(out, utf8);
    return out;
}

#if __has_include(<GDPromoCore/GDPromoCore.h>)
#import <GDPromoCore/GDPromoCore.h>

@interface GDPromoCoreUnityListener : NSObject <GDPListener>
@property (nonatomic, copy) NSString* callbackObject;
@end

@implementation GDPromoCoreUnityListener
- (void)onStateChangedStateJson:(NSString*)stateJson
{
    if (self.callbackObject.length > 0) UnitySendMessage(self.callbackObject.UTF8String, "OnCoreState", stateJson.UTF8String);
}
@end

static GDPCore* sCore;
static GDPromoCoreUnityListener* sListener;

extern "C" int GDPromoCore_Start(const char* appKey, const char* serverUrl, const char* playerId, const char* gamesJson, const char* callbackObject, int verbose)
{
    if (sCore != nil) return 1;
    GDPCore* core = [[GDPIos shared] create];
    core.verboseLogging = verbose != 0;
    GDPromoCoreUnityListener* listener = [GDPromoCoreUnityListener new];
    listener.callbackObject = callbackObject ? @(callbackObject) : @"";
    [core setListenerListener:listener];
    BOOL ok = [core startAppKey:(appKey ? @(appKey) : @"")
                      serverUrl:(serverUrl ? @(serverUrl) : @"")
                       playerId:(playerId && playerId[0] ? @(playerId) : nil)
                           host:@"unity"
              promotedGamesJson:(gamesJson ? @(gamesJson) : nil)];
    if (!ok) return 0;
    sCore = core;
    sListener = listener;
    [listener onStateChangedStateJson:core.stateJson];
    return 1;
}

extern "C" void GDPromoCore_SetLevel(int level) { [sCore setLevelLevel:level]; }
extern "C" const char* GDPromoCore_StateJson(void) { return GDPCopy(sCore.stateJson); }
extern "C" const char* GDPromoCore_Version(void) { return GDPCopy(GDPCore.companion.VERSION); }
extern "C" void GDPromoCore_Stop(void) { [sCore stop]; sCore = nil; sListener = nil; }

#else

extern "C" int GDPromoCore_Start(const char*, const char*, const char*, const char*, const char*, int) { return 0; }
extern "C" void GDPromoCore_SetLevel(int) {}
extern "C" const char* GDPromoCore_StateJson(void) { return GDPCopy(nil); }
extern "C" const char* GDPromoCore_Version(void) { return GDPCopy(nil); }
extern "C" void GDPromoCore_Stop(void) {}

#endif

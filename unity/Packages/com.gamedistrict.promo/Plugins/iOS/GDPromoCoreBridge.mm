// C entry points Unity calls for the Kotlin Multiplatform core (bridge protocol v1, design §3.4–§3.5; ADR-0005).
// Unity calls arrive on the main thread, where the core lives. Messages go back with
// UnitySendMessage(callbackObject, "OnCoreMessage", envelope). When GDPromoCore.xcframework is not in the
// build, the same symbols exist as stubs so IL2CPP still links and C# falls back to its own backend.
#import <Foundation/Foundation.h>
#include <string.h>
#include <stdlib.h>

extern "C" void UnitySendMessage(const char* obj, const char* method, const char* msg);

// IL2CPP frees strings returned to C# with free(), so hand back malloc'd copies.
static const char* GDPCopy(NSString* value)
{
    const char* utf8 = (value ?: @"").UTF8String;
    char* out = (char*)malloc(strlen(utf8) + 1);
    strcpy(out, utf8);
    return out;
}

#if __has_include(<GDPromoCore/GDPromoCore.h>)
static NSString* GDPString(const char* value) { return value ? @(value) : @""; }

#import "GDPromoShell.h"

@interface GDPromoCoreUnityListener : NSObject <GDPListener>
@property (nonatomic, copy) NSString* callbackObject;
@end

@implementation GDPromoCoreUnityListener
- (void)onMessageMessageJson:(NSString*)messageJson
{
    if (self.callbackObject.length > 0) UnitySendMessage(self.callbackObject.UTF8String, "OnCoreMessage", messageJson.UTF8String);
}
@end

static GDPCore* sCore;
static GDPromoShell* sShell;
static GDPromoCoreUnityListener* sListener;
static int sLevel;   // kept when C# sets the level before Start
static BOOL sVerbose;

extern "C" int GDPromoCore_Start(const char* appKey, const char* serverUrl, const char* optionsJson, const char* callbackObject)
{
    GDPCBridgeOptions* options = [GDPCBridgeOptions.companion parseJson:(optionsJson ? @(optionsJson) : nil)];
    if (options == nil) { NSLog(@"[GDPromo] bridge_version_mismatch: bad options"); return 0; }
    if (sCore == nil) {
        sShell = [GDPromoShell new];
        sCore = [sShell makeCore];
        sListener = [GDPromoCoreUnityListener new];
        [sCore setListenerListener:sListener];
        [sCore setLevelLevel:sLevel];
    }
    sListener.callbackObject = GDPString(callbackObject);
    sCore.verboseLogging = options.verbose || sVerbose;
    if (![sCore startAppKey:GDPString(appKey) serverUrl:GDPString(serverUrl) options:options.options]) return 0;
    [sListener onMessageMessageJson:sCore.stateJson];
    return 1;
}

extern "C" void GDPromoCore_SetLevel(int level) { sLevel = level; [sCore setLevelLevel:level]; }
extern "C" void GDPromoCore_SetVerbose(int verbose) { sVerbose = verbose != 0; sCore.verboseLogging = sVerbose; }
extern "C" int GDPromoCore_IconTapped(void) { return [sCore iconTapped] ? 1 : 0; }
extern "C" const char* GDPromoCore_StateJson(void) { return GDPCopy(sCore.stateJson); }
extern "C" const char* GDPromoCore_Version(void) { return GDPCopy(GDPCore.companion.VERSION); }
extern "C" void GDPromoCore_Stop(void) { [sCore stop]; }

#else

extern "C" int GDPromoCore_Start(const char*, const char*, const char*, const char*) { return 0; }
extern "C" void GDPromoCore_SetLevel(int) {}
extern "C" void GDPromoCore_SetVerbose(int) {}
extern "C" int GDPromoCore_IconTapped(void) { return 0; }
extern "C" const char* GDPromoCore_StateJson(void) { return GDPCopy(nil); }
extern "C" const char* GDPromoCore_Version(void) { return GDPCopy(nil); }
extern "C" void GDPromoCore_Stop(void) {}

#endif

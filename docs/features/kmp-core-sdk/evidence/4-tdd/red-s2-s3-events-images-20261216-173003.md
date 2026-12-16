Proof for: Slices S2 events and S3 images: new tests fail before implementation
Date: 2026-12-16 17:30   Commit/build: f930494992fe13b6e202be705694c14f7642c745   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout f930494992fe && bash -c cd native && ./gradlew --offline -q --continue :sdk:jvmTest 2>&1 | grep 'tests completed'; python3 /private/tmp/claude-501/s/375464240862/scratchpad/list_results.py EventsAndImages; exit 1

| Field | Value |
|---|---|
| Result | **FAIL** (exit 1) |
| Branch | HEAD |
| Working tree | clean |
| Duration | 3.4s |

## Output
```
63 tests completed, 22 failed
FAIL imageCacheEvictsTheLeastRecentlyUsedAbove20MB[jvm] kotlin.NotImplementedError: An operation is not implemented: S3
FAIL aCrashWhileWritingLosesOnlyThatEvent[jvm] java.lang.AssertionError: expected:&lt;2&gt; but was:&lt;0&gt;
FAIL missingImagesSkipTheItemAndAreReportedOnce[jvm] java.lang.AssertionError: {&quot;v&quot;:1,&quot;type&quot;:&quot;state&quot;,&q
FAIL imagesOutsideTheSizeRulesCountAsMissing[jvm] java.lang.AssertionError: {&quot;v&quot;:1,&quot;type&quot;:&quot;state&quot;,&q
FAIL fullScreenSeenTappedAndClosed[jvm] java.lang.AssertionError: expected:&lt;1&gt; but was:&lt;0&gt;
FAIL eventsSurviveARestartWithTheSameId[jvm] java.util.NoSuchElementException: List is empty.
FAIL errorIsSentOncePerReasonPerSession[jvm] java.lang.AssertionError: expected:&lt;1&gt; but was:&lt;0&gt;
FAIL iconWaitsForItsImagesAndGivesTheHostAFile[jvm] java.lang.AssertionError: images not loaded yet
FAIL holdoutIsRecordedOncePerSession[jvm] java.lang.AssertionError: expected:&lt;1&gt; but was:&lt;0&gt;
PASS cachedImagesAreNotDownloadedAgain[jvm] 
FAIL throttledEventsAreRetried[jvm] java.lang.AssertionError: expected:&lt;2&gt; but was:&lt;0&gt;
FAIL eventLogKeepsTheNewest500[jvm] kotlin.NotImplementedError: An operation is not implemented: S2
FAIL pinnedImagesAreEvictedLast[jvm] kotlin.NotImplementedError: An operation is not implemented: S3
FAIL iconSeenOncePerAppearance[jvm] java.lang.AssertionError: expected:&lt;1&gt; but was:&lt;0&gt;
FAIL eventsCarryEveryContractField[jvm] java.util.NoSuchElementException: List is empty.
FAIL legacyEventsAreImportedOnceWithTheirIds[jvm] java.lang.AssertionError: expected:&lt;[legacy-1, legacy-2]&gt; but was:&lt;[]&g
FAIL permanentRejectionDropsTheEvent[jvm] java.lang.AssertionError: expected:&lt;1&gt; but was:&lt;0&gt;
FAIL eventLogIsAppendOnly[jvm] java.lang.NullPointerException
FAIL killSwitchPausesSending[jvm] java.lang.AssertionError: sending resumes
FAIL onlyTheFirstTwoShowableItemsArePrefetched[jvm] java.lang.AssertionError: expected:&lt;[i2.png, c2.jpg, i3.png, c3.jpg]&gt; but 
FAIL eventsWaitUntilAcceptedAndKeepTheirIdOnRetry[jvm] java.util.NoSuchElementException: List is empty.
FAIL aCorruptCachedImageIsDownloadedAgain[jvm] java.util.NoSuchElementException: Collection contains no element matching the pr
FAIL promoPayloadHasTheCreativeFile[jvm] java.lang.AssertionError: {&quot;v&quot;:1,&quot;item_id&quot;:1,&quot;name&quot
```

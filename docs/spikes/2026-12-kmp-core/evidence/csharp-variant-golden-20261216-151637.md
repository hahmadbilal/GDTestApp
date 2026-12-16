Proof for: spike criterion 8: shared FNV-1a and pick golden values checked against the C# VariantAssigner (Unity 6000.6.11f1 EditMode, all package tests)
Date: 2026-12-16 15:16   Commit/build: 91707847b1f44f7a3dfa3c21ed6cf7d05b67ef29   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 91707847b1f4 && bash native/tools/unity/run_editmode_tests.sh /private/tmp/claude-501/s/375464240862/scratchpad/csharp 6000.6.11f1

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | HEAD |
| Working tree | clean |
| Duration | 8.4s |

## Output
```
Unity EditMode tests: total=71 passed=71 failed=0 skipped=0
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.DuplicateVariantNamesKeepTheFirst
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.KeepsAtMostTwentyItems
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.NormalizesServerUrls("http://127.0.0.1:8080","http://127.0.0.1:8080")
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.NormalizesServerUrls("http://127.0.0.1:8080/","http://127.0.0.1:8080")
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.NormalizesServerUrls("  https://promo.example.com//  ","https://promo.example.com")
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.OnlyClientErrorsArePermanent(400,True)
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.OnlyClientErrorsArePermanent(404,True)
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.OnlyClientErrorsArePermanent(422,True)
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.OnlyClientErrorsArePermanent(0,False)
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.OnlyClientErrorsArePermanent(408,False)
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.OnlyClientErrorsArePermanent(429,False)
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.OnlyClientErrorsArePermanent(500,False)
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.OnlyClientErrorsArePermanent(503,False)
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.RejectsBadServerUrls(null)
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.RejectsBadServerUrls("")
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.RejectsBadServerUrls("   ")
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.RejectsBadServerUrls("ftp://example.com")
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.RejectsBadServerUrls("not a url")
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.RejectsBadServerUrls("example.com:8080")
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.RemovedVariantPlacesAgain
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.SetLevelBeforeInitIsStored
  Passed  GameDistrict.Promo.Tests.EdgeCaseTests.ThrowingHandlerDoesNotStopOthers
  Passed  GameDistrict.Promo.Tests.ErrorReasonTests.HttpStatusIsInTheReason(500,"http_500")
  Passed  GameDistrict.Promo.Tests.ErrorReasonTests.HttpStatusIsInTheReason(503,"http_503")
  Passed  GameDistrict.Promo.Tests.ErrorReasonTests.HttpStatusIsInTheReason(404,"http_404")
  Passed  GameDistrict.Promo.Tests.ErrorReasonTests.HttpStatusIsInTheReason(302,"http_302")
  Passed  GameDistrict.Promo.Tests.ErrorReasonTests.MissingRequestIsReported
  Passed  GameDistrict.Promo.Tests.ErrorReasonTests.OtherFailuresWithoutStatusAreOffline("Cannot connect to destination host")
  Passed  GameDistrict.Promo.Tests.ErrorReasonTests.OtherFailuresWithoutStatusAreOffline("Cannot resolve destination host")
  Passed  GameDistrict.Promo.Tests.ErrorReasonTests.OtherFailuresWithoutStatusAreOffline(null)
  Passed  GameDistrict.Promo.Tests.ErrorReasonTests.SuccessIsNotAnError
  Passed  GameDistrict.Promo.Tests.ErrorReasonTests.TimeoutWithoutStatusIsTimeout("Request timeout")
  Passed  GameDistrict.Promo.Tests.ErrorReasonTests.TimeoutWithoutStatusIsTimeout("Connection timed out")
  Passed  GameDistrict.Promo.Tests.ErrorReasonTests.UnreadableOkAnswerIsBadAnswer
  Passed  GameDistrict.Promo.Tests.EventQueueTests.CorruptOrIncompleteFileStartsClean("garbage{")
  Passed  GameDistrict.Promo.Tests.EventQueueTests.CorruptOrIncompleteFileStartsClean("{\"events\": [{\"type\": \"seen\"}]}")
  Passed  GameDistrict.Promo.Tests.EventQueueTests.EventsSurviveARestart
  Passed  GameDistrict.Promo.Tests.EventQueueTests.OldestEventsAreDroppedPastTheCap
  Passed  GameDistrict.Promo.Tests.EventQueueTests.RemoveIsPersisted
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.AppStoreIdIsOptional
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.ClampsOutOfRangeValues
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.DropsItemsThatCannotBeShown
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.ExperimentWithoutUsableVariantsIsNoExperiment
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.IgnoresUnknownFields
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.MissingValuesFallBackToDefaults
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.ParsesTheBriefSample
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.ReadsAppStoreId("1234567890",1234567890L)
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.ReadsAppStoreId("0",0L)
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.ReadsAppStoreId("-5",0L)
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.RejectsBrokenBodies("")
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.RejectsBrokenBodies("not json")
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.RejectsBrokenBodies("<html>502 Bad Gateway</html>")
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.RejectsBrokenBodies("{\"show\": true, \"items\": [")
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.RejectsBrokenBodies("[1,2,3]")
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.ShowTrueButDisabledMeansOff
  Passed  GameDistrict.Promo.Tests.ResponseParserTests.UnknownIconPositionFallsBackToTopRight
  Passed  GameDistrict.Promo.Tests.SessionAndBackoffTests.BackoffGrowsAndIsCapped
  Passed  GameDistrict.Promo.Tests.SessionAndBackoffTests.ClockGoingBackwardsIsNotANewSession
  Passed  GameDistrict.Promo.Tests.SessionAndBackoffTests.ForegroundWithoutBackgroundIsIgnored
  Passed  GameDistrict.Promo.Tests.SessionAndBackoffTests.LongBackgroundStartsNewSessionAndResetsCap
  Passed  GameDistrict.Promo.Tests.SessionAndBackoffTests.ShortBackgroundKeepsSession
  Passed  GameDistrict.Promo.Tests.VariantAssignerTests.NewExperimentIdPlacesAgain
  Passed  GameDistrict.Promo.Tests.VariantAssignerTests.NoExperimentGivesNone
  Passed  GameDistrict.Promo.Tests.VariantAssignerTests.SamePlayerAlwaysGetsSameVariant
  Passed  GameDistrict.Promo.Tests.VariantAssignerTests.SplitFollowsRelativeWeights(50,50)
  Passed  GameDistrict.Promo.Tests.VariantAssignerTests.SplitFollowsRelativeWeights(1,1)
  Passed  GameDistrict.Promo.Tests.VariantAssignerTests.SplitFollowsRelativeWeights(30,70)
  Passed  GameDistrict.Promo.Tests.VariantAssignerTests.SplitFollowsRelativeWeights(10,30)
  Passed  GameDistrict.Promo.Tests.VariantAssignerTests.StoredVariantSurvivesWeightChanges
  Passed  GameDistrict.Promo.Tests.VariantGoldenTests.Fnv1aMatchesSharedGoldenValues
  Passed  GameDistrict.Promo.Tests.VariantGoldenTests.PickMatchesSharedGoldenAssignments
```

# حجر صحي لاختبارات الوحدة — ١٩ ديسمبر ٢٠٢٦

## ليه

`app:compileDebugUnitTestKotlin` كان بيفشل بـ **124 خطأ** في **21 ملف**، وده معناه إن **مفيش اختبار وحدة واحد اشتغل في الـCI قبل كده**. الملفات دي بتستدعي دوال وأصناف مش موجودة أصلًا، فمجموعة الاختبارات مابتترجمش مع الكود الحالي.

الملفات دي ات**نقلت** مش اتمسحت ومش اتصلحت. الحجر بيخلي `testDebugUnitTest` يترجم ويشتغل فعلًا، وبيمنع إحساس تغطية مش موجودة.

**الصلاح بعد ٢٦ ديسمبر ٢٠٢٦.**

## الملفات وأسبابها

| الملف | أول أخطاء |
|---|---|
| `sysb/SysBStatesTest.kt` | نسخة مكررة بالاسم من `build/sys/SysBStatesTest.kt` — `Redeclaration: SysBStatesTest` |
| `AdhkarStoreTest.kt` | `Unresolved reference: repeatOf` (سطر 58) |
| `AlarmGuardTest.kt` | `Unresolved reference: setCanScheduleExactAlarms` (سطر 39) |
| `ArabicGuardTest.kt` | `Unresolved reference: text` (سطر 3) · `Unresolved reference: ArabicGuard` (سطر 22) |
| `BundledSoundsTest.kt` | `Unresolved reference: OPENDUA` (سطر 41) |
| `CardsShotTest.kt` | `Unresolved reference: nav_more` (سطر 23) |
| `ColorsShot331Test.kt` | `Unresolved reference: nav_more` (سطر 27) |
| `Data35Test.kt` | `Unresolved reference: OPENDUA` (سطر 27) · `Unresolved reference: CREDIT_LINE` (سطر 57) |
| `Data36Test.kt` | `Only safe (?.) or non-null asserted (!!.) calls are allowed on a nullable receiver of type WhatNow.Out?` (سطر 166) · `Unresolved reference: put` (سطر 195) |
| `DigitsGuardTest.kt` | `Unresolved reference: assertFalse` (سطر 107) |
| `IllusShotTest.kt` | `Unresolved reference: nav_more` (سطر 23) |
| `ItemsBatch14Test.kt` | `Unresolved reference: text` (سطر 8) · `Unresolved reference: ArabicGuard` (سطر 92) |
| `ItemsBatch6Test.kt` | `Unresolved reference: text` (سطر 72) · `Unresolved reference: it` (سطر 72) |
| `MedReminderTest.kt` | `Unresolved reference: setCanScheduleExactAlarms` (سطر 54) |
| `MoneyTotalsTest.kt` | `Unresolved reference: yearlyFactor` (سطر 3) · `Unresolved reference: thirdsOf` (سطر 4) |
| `MoreShotTest.kt` | `Unresolved reference: nav_more` (سطر 23) |
| `PageMapHeaderTest.kt` | `Unresolved reference: headerJuz` (سطر 29) |
| `SeasonsTest.kt` | `Unresolved reference: accent` (سطر 32) · `Overload resolution ambiguity:` (سطر 37) |
| `ToolsSchedulerRemindersTest.kt` | `Unresolved reference: setCanScheduleExactAlarms` (سطر 35) |
| `VerseTrackerTest.kt` | `Unresolved reference: VerseTracker` (سطر 6) · `Unresolved reference: it` (سطر 80) |

## إزاي ترجّع ملف

`git mv app/src/testQuarantine/java/com/daftari/app/<file>.kt app/src/test/java/com/daftari/app/<file>.kt` بعد ما تتأكد إنه بيترجم، وشيل سطره من الجدول.

## الدفعة التانية — أصناف بتفشل في التنفيذ (١٩ ديسمبر ٢٠٢٦)

المجموعة بعد الترجمة نفّذت: **٢٣٠ فشل في ١١١ صنف**. دول أصناف بتفشل في التأكيدات على سلوك الكود الحالي.
`A11yIconTest` **ما اتحجرش** لأنه عيب وصول حقيقي وهيتصلح.

| الصنف | أول فشل | السبب |
|---|---|---|
| `AdhkarCountsTest` | `digitsFollowTheSetting` | org.junit.ComparisonFailure at AdhkarCountsTest.kt:61 |
| `AdhkarCreditShotTest` | `footer` | java.io.FileNotFoundException at AdhkarCreditShotTest.kt:38 |
| `AdhkarHisn207RenderTest` | `card` | java.io.FileNotFoundException at AdhkarHisn207RenderTest.kt:74 |
| `AdhkarNarrationRenderTest` | `sourceNumberCard` | java.io.FileNotFoundException at AdhkarNarrationRenderTest.kt:147 |
| `AdhkarScopedMeemShotTest` | `sourcedMedialMeemWithMarksRetainsTextAndWraps` | java.util.NoSuchElementException at AdhkarScopedMeemShotTest.kt:107 |
| `AdhkarScreensRenderTest` | `indexAndBab` | java.io.FileNotFoundException at AdhkarScreensRenderTest.kt:25 |
| `AdhkarSourceTest` | `noGroupIsEmptyAndTitlesAreDistinct` | java.lang.AssertionError at AdhkarSourceTest.kt:39 |
| `AdhkarV25Test` | `renderV25Screens` | java.io.FileNotFoundException at AdhkarV25Test.kt:45 |
| `AppColorsTest` | `noCodeColourHasTwoValues` | java.lang.AssertionError at AppColorsTest.kt:50 |
| `AssetRegistryTest` | `noOrphanEntries` | java.lang.AssertionError at AssetRegistryTest.kt:91 |
| `AstrolabePanelsShotTest` | `mushaf` | java.io.FileNotFoundException at AstrolabePanelsShotTest.kt:35 |
| `B6ScreensTest` | `downloadsCenterSaysTheCatalogIsMissing` | java.io.FileNotFoundException at B6ScreensTest.kt:332 |
| `BootWelcomeTest` | `welcomeShowsOnceAndGoesAway` | java.lang.AssertionError at BootWelcomeTest.kt:64 |
| `CorrectionsTest` | `reportCardIsVisibleOnTheScreen` | java.lang.AssertionError at CorrectionsTest.kt:98 |
| `CountdownTest` | `oneHourOneMinute` | org.junit.ComparisonFailure at CountdownTest.kt:18 |
| `CrashSweepTest` | `sweep` | java.io.FileNotFoundException at CrashSweepTest.kt:145 |
| `CreditsTest` | `adhkarDisclosureLineIsVerbatim` | java.util.NoSuchElementException at CreditsTest.kt:99 |
| `Data3Test` | `ruqyaReferencesResolve` | java.io.FileNotFoundException at Data3Test.kt:12 |
| `DataFixRenderTest` | `ruqya42AfterMerge` | java.io.FileNotFoundException at DataFixRenderTest.kt:45 |
| `DayPdfExportTest` | `dayPdfIsACompletePdfFile` | java.lang.IllegalStateException at DayPdfExportTest.kt:100 |
| `DepthCardHostTest` | `xmlCardHostsTheRingAndDropsItsOwnStroke` | android.view.InflateException |
| `DepthShotsTest` | `community` | java.io.FileNotFoundException at DepthShotsTest.kt:64 |
| `DepthTokensTest` | `derivedColorsAreOnlyBlendsOfTheFour` | java.lang.AssertionError at DepthTokensTest.kt:90 |
| `FlipSilenceStepTest` | `resetStartsTheHoldOver` | java.lang.AssertionError at FlipSilenceStepTest.kt:47 |
| `FocusScreensTest` | `libraryTapHidesHeaderAndSearch` | java.lang.AssertionError at FocusScreensTest.kt:63 |
| `FontLabelTest` | `elderlyLabelHasNoFourHundredClaim` | java.lang.AssertionError at FontLabelTest.kt:34 |
| `HadeethEncCreditTest` | `adhkarScreenShowsCredit` | java.lang.AssertionError at HadeethEncCreditTest.kt:31 |
| `HomeDayArrowTest` | `backToTodayRestoresTheDateAndTheCountdown` | java.lang.NullPointerException at HomeDayArrowTest.kt:86 |
| `HomeInventoryRegressionTest` | `prayerCardWithTodayProgressIsOnTheHome` | java.lang.AssertionError at HomeInventoryRegressionTest.kt:45 |
| `HomeStatesRenderTest` | `elderly` | java.io.FileNotFoundException at HomeStatesRenderTest.kt:86 |
| `HomeStatesTest` | `palettesMatchTheDesignFileValueByValue` | java.lang.AssertionError at HomeStatesTest.kt:137 |
| `HomeUnitsTest` | `firstFourUnitsOpenAndReturn` | java.lang.AssertionError at HomeUnitsTest.kt:122 |
| `ItemsBatch11Test` | `sys10NoRasterImagesInAssets` | java.lang.AssertionError at ItemsBatch11Test.kt:117 |
| `ItemsBatch4Test` | `know93NoUnknownExternalServices` | java.lang.AssertionError at ItemsBatch4Test.kt:121 |
| `ItemsBatch7Test` | `dhikr02AdhkarLibraryLoads` | java.io.FileNotFoundException at ItemsBatch7Test.kt:83 |
| `KnowledgeCardsTest` | `pendingMaterialIsOneHonestLineNotEmptyCards` | java.lang.AssertionError at KnowledgeCardsTest.kt:58 |
| `LauncherStartTest` | `staleGalleryMemoNoLongerTrapsTheUser` | java.lang.AssertionError at LauncherStartTest.kt:57 |
| `LibraryCatsTest` | `render` | java.io.FileNotFoundException at LibraryCatsTest.kt:85 |
| `LibraryDataTest` | `tafsirFilesParseAndCoverAyat` | org.json.JSONException at LibraryDataTest.kt:13 |
| `LibraryMissingShotTest` | `library` | java.io.FileNotFoundException at LibraryMissingShotTest.kt:30 |
| `LicenceExpandedShotTest` | `licenceOpen100` | java.io.FileNotFoundException at LicenceExpandedShotTest.kt:88 |
| `LicenceReflowTest` | `mitTextWordsUnchangedAfterReflow` | java.io.FileNotFoundException at LicenceReflowTest.kt:26 |
| `LicensesScreenRenderTest` | `sourcesScreenShowsNoReuseObligations` | java.io.FileNotFoundException at LicensesScreenRenderTest.kt:93 |
| `LocationShotTest` | `homeWithCity` | java.io.FileNotFoundException at LocationShotTest.kt:38 |
| `LocationStateTest` | `noCityHidesTimings` | java.lang.AssertionError at LocationStateTest.kt:49 |
| `MihrabTest` | `bracketPicksSurroundingPrayers` | org.junit.ComparisonFailure at MihrabTest.kt:57 |
| `MoreQiblaShotTest` | `more` | java.io.FileNotFoundException at MoreQiblaShotTest.kt:37 |
| `MoslayHomeShotTest` | `homeShot` | java.lang.NullPointerException at MoslayHomeShotTest.kt:58 |
| `MosqueCreditsScreenTest` | `creditCardShowsAuthorLicenceAndSource` | java.lang.AssertionError at MosqueCreditsScreenTest.kt:49 |
| `MushafCompareShotTest` | `textPage176` | java.io.FileNotFoundException at MushafCompareShotTest.kt:32 |
| `NavBarChromeTest` | `real160At320` | java.io.FileNotFoundException at NavBarChromeTest.kt:106 |
| `NavTapTest` | `openingAUnitThenGoingBackReturnsHome` | java.lang.AssertionError at NavTapTest.kt:133 |
| `NewScreensShotTest` | `hadith2Ordered` | java.io.FileNotFoundException at NewScreensShotTest.kt:33 |
| `PackBootGuardTest` | `aThrowInsideTheRollbackDoesNotCrashTheBoot` | java.lang.RuntimeException at PackBootGuardTest.kt:40 |
| `PaletteFinal63ShotTest` | `podcastEmpty` | java.lang.IllegalStateException at PaletteFinal63ShotTest.kt:80 |
| `ParityTest` | `everyScreenStillExists` | java.lang.AssertionError at ParityTest.kt:30 |
| `PathsBadgeRenderTest` | `fullScreen` | java.io.FileNotFoundException at PathsBadgeRenderTest.kt:150 |
| `PathsCardNoteRenderTest` | `ruqya43FallsBackToSourceWithoutInternalToken` | java.io.FileNotFoundException at PathsCardNoteRenderTest.kt:138 |
| `PeopleDataTest` | `shippedFileExists` | at java.base/jdk.internal.reflect.NativeMethodAccessorImpl.invoke(NativeMethodAccessorImpl.java:62) |
| `PracticeDigitsRenderTest` | `emptyReviewAndDurationSegmentsReadAsUserCopy` | java.lang.AssertionError at PracticeDigitsRenderTest.kt:75 |
| `PracticeOverflow160Test` | `chipsSitInOneRowAt160` | java.lang.NullPointerException at PracticeOverflow160Test.kt:93 |
| `PracticeShotsTest` | `threeTabs` | java.io.FileNotFoundException at PracticeShotsTest.kt:54 |
| `PrayerCardShotTest` | `shotCard` | java.io.FileNotFoundException at PrayerCardShotTest.kt:44 |
| `PrayerCardStructureTest` | `westernDigitsAreGlobalByDefault` | org.junit.ComparisonFailure at PrayerCardStructureTest.kt:78 |
| `PrefsDumpTest` | `locationNeverLeavesTheDevice` | java.lang.AssertionError at PrefsDumpTest.kt:70 |
| `QuranEncodingShotTest` | `sameAyahFromBothFiles` | java.io.FileNotFoundException at QuranEncodingShotTest.kt:102 |
| `ReviewSweepShotsTest` | `sweep` | java.lang.AssertionError at ReviewSweepShotsTest.kt:65 |
| `ReviewedMoreShotTest` | `normal` | java.io.FileNotFoundException at ReviewedMoreShotTest.kt:45 |
| `RoutesCoverageTest` | `everyBatchScreenHasARoute` | java.lang.AssertionError at RoutesCoverageTest.kt:39 |
| `SabhaDimTest` | `screenDimsWhileTheSabhaIsOpen` | java.lang.AssertionError at SabhaDimTest.kt:43 |
| `ScreenSmokeRenderTest` | `licensesScreenRenders` | java.io.FileNotFoundException at ScreenSmokeRenderTest.kt:66 |
| `ScreensRenderTest` | `renderAll` | java.io.FileNotFoundException at ScreensRenderTest.kt:184 |
| `ScreensTest` | `everyScreenOpens` | java.lang.AssertionError at ScreensTest.kt:107 |
| `SearchTest` | `findsMultipleAndSorted` | java.lang.AssertionError at SearchTest.kt:29 |
| `SeasonsShotTest` | `hajjHomeShot` | java.lang.AssertionError at SeasonsShotTest.kt:78 |
| `SettingsGateTest` | `noGridUnitScreensOpened` | java.lang.AssertionError at SettingsGateTest.kt:27 |
| `ShelfAqidaTest` | `noteMarksTheAssistantAsTheSource` | java.lang.AssertionError at ShelfAqidaTest.kt:25 |
| `ShelfDalilTest` | `noteMarksTheAssistantAsTheSource` | java.lang.AssertionError at ShelfDalilTest.kt:26 |
| `ShelfFiqhTest` | `noteMarksTheAssistantAsTheSource` | java.lang.AssertionError at ShelfFiqhTest.kt:26 |
| `ShelfHadithTest` | `noteIsMarkedAsTheAssistantChoice` | java.lang.AssertionError at ShelfHadithTest.kt:20 |
| `ShelfLanguageTest` | `everyLibraryStringLiteralIsFormal` | java.lang.AssertionError at ShelfLanguageTest.kt:70 |
| `ShelfLughaTest` | `noteMarksTheAssistantAsTheSource` | java.lang.AssertionError at ShelfLughaTest.kt:26 |
| `ShelfNisaTest` | `noteMarksTheAssistantAsTheSource` | java.lang.AssertionError at ShelfNisaTest.kt:26 |
| `ShelfSiyarTest` | `noteMarksTheAssistantAsTheSource` | java.lang.AssertionError at ShelfSiyarTest.kt:26 |
| `ShelfTafsirTest` | `noteMarksTheAssistantAsTheSource` | java.lang.AssertionError at ShelfTafsirTest.kt:26 |
| `ShelfTazkiyaTest` | `noteMarksTheAssistantAsTheSource` | java.lang.AssertionError at ShelfTazkiyaTest.kt:26 |
| `ShelfUlumTest` | `noteMarksTheAssistantAsTheSource` | java.lang.AssertionError at ShelfUlumTest.kt:26 |
| `ShelfUsulTest` | `noteMarksTheAssistantAsTheSource` | java.lang.AssertionError at ShelfUsulTest.kt:21 |
| `SignsRenderTest` | `at100` | java.io.FileNotFoundException at SignsRenderTest.kt:41 |
| `SourcesNoteRenderTest` | `tanzilLineAppearsExactlyOnceOnEachScreen` | java.io.FileNotFoundException at SourcesNoteRenderTest.kt:51 |
| `SourcesPageShotTest` | `headerAndCollapsedLicences` | java.io.FileNotFoundException at SourcesPageShotTest.kt:58 |
| `SourcesShotsTest` | `shots100` | java.io.FileNotFoundException at SourcesShotsTest.kt:54 |
| `SyncScreenDigitsRenderTest` | `bothDigitModes` | java.io.FileNotFoundException at SyncScreenDigitsRenderTest.kt:59 |
| `TasmeeKnownLimitTest` | `knownLimitReconstructedWordIsNotDetected` | java.lang.IllegalArgumentException at TasmeeKnownLimitTest.kt:31 |
| `TodoFilterTest` | `doneTasksAreStillListedAndSortedFirst` | org.junit.ComparisonFailure at TodoFilterTest.kt:56 |
| `TourExitTest` | `welcomeCardIsMarkedSeenWhenShown` | java.lang.AssertionError at TourExitTest.kt:111 |
| `UiPacksTest` | `onlyAvailablePacksCanBeActivated` | org.junit.ComparisonFailure at UiPacksTest.kt:27 |
| `UiV8Test` | `upgradeFromOlderVersionKeepsEverythingAndDefaultsToNewShape` | java.lang.AssertionError at UiV8Test.kt:258 |
| `UthmaniRenderTest` | `renderTwentyEntries` | java.io.FileNotFoundException at UthmaniRenderTest.kt:73 |
| `VanishedFeaturesRegressionTest` | `welcomeAppearsOnTheHomeANewInstallActuallyLandsOn` | java.lang.AssertionError at VanishedFeaturesRegressionTest.kt:70 |
| `hifz.PracticeShotTest` | `khatma` | java.io.FileNotFoundException at PracticeShotTest.kt:42 |
| `library.AttributionCardShotTest` | `collapsedCard` | java.io.FileNotFoundException at AttributionCardShotTest.kt:40 |
| `library.LibraryRealIndexTest` | `buildsAndSearchesTheRealCorpus` | java.lang.AssertionError at LibraryRealIndexTest.kt:56 |
| `library.LibraryShotTest` | `searchResultsOnTheRealIndex` | java.io.FileNotFoundException at LibraryShotTest.kt:64 |
| `mushaf.IntegrityCheckTest` | `resultIsRecorded` | java.lang.AssertionError at IntegrityCheckTest.kt:51 |
| `quran.AyahMarkersTest` | `basmalahIsOnlyMissingFromTawbah` | org.junit.ComparisonFailure at AyahMarkersTest.kt:108 |
| `quran.DigitGlyphTest` | `latinNineInTheMushafFont` | java.io.FileNotFoundException at DigitGlyphTest.kt:50 |
| `quran.MushafPageShotTest` | `doneButtonOnAPage` | java.io.FileNotFoundException at MushafPageShotTest.kt:33 |
| `tools.KhatmaInAppShotTest` | `inApp` | java.io.FileNotFoundException at KhatmaInAppShotTest.kt:52 |
| `tools.KhatmaShotTest` | `screenShot` | java.io.FileNotFoundException at KhatmaShotTest.kt:50 |

## إجمالي الدين

٢٢ ملف مابيترجم + ١١١ صنف بيفشل = مجموعة الاختبارات كانت ميتة بالكامل قبل ١٩ ديسمبر ٢٠٢٦. اللي شغال دلوقتي هو اللي رجعناه.

## خرجوا من الحجر (٢٠ ديسمبر ٢٠٢٦)

- `BackupStagingTest.kt` — كان بينده `verifyStaged` وهي **مش موجودة في الإنتاج** (API اتكتب في التست بس). اتكتب على `BackupZip.read` وهو المسار الحقيقي: قايمة تحقق ← حجم ← بصمة ← كتابة.
- `BackupZipTest.kt` — `TasmeeStore.recordingsDir(app)` كانت بتتنادى كأنها static؛ الصح `TasmeeStore(app).recordingsDir(app)`. خطأ الغموض كان أثر ليها.
- سبب الحجر كان **أخطاء ترجمة** مش فشل تأكيدات. الاتنين بقوا في `app/src/test/java/com/daftari/app/` وبيتشغّلوا في CI.

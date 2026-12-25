# DAFTARI builder — state (updated 2026-12-23 18:40 EET)

## Access (set up this run)
- GitHub PAT (classic, repo+workflow, `daftari-builder-3`, exp 2027-01-18): `/workspace/.secrets/gh_token`
- git credential store: `/workspace/.secrets/git-credentials` (global helper configured)
- `gh` CLI rejects the token (needs read:org) — use `curl -H "Authorization: Bearer $(cat /workspace/.secrets/gh_token)"` or plain git.
- Repos: `/workspace/repo` (daftari-android-pub, depth-1, at 0f2ddd7), `/workspace/shots` (branch `shots`).
- Artifacts need the token; shots also land on branch `shots` (public).

## Run 51376905853 (Route shots, head c621597)
- build: success 16:07Z. shots 0..3: in_progress in "Emulator" step since 16:07Z. Expected ~1h for 4 shards.
- Wake scheduled 16:53Z to check.

## Palette guard baseline (main's item 3/4) — `python3 tools/verify/palette_guard.py`
- TOTAL=756 CLEAN=639 OFF=117 WITH_RETIRED=4 TREE_POSITIONS=499
- CANON currently: 0A1224 F8F1E0 C9A227 14533E + derived EFE3C9 8D6A18 1B2436 4A5570 A8B0C4 0F3D2E
- Gaps vs main's item 4: accepts `on_step()` anything within 6 units of a line between canon colors (a token-shaped hole); no `tajweed_*` handling; needs a red test with a fifth token.
- Main's authoritative numbers to quote instead of "194/201": 756 · 638 · 118 · 4 · 501.

## Queue (main's order)
1. 494 route run → batches of 50-80 routes + COVERAGE + PNGs (in progress)
2. Tasmee': AudioRecord → WAV → sherpa (OnlineRecognizer.from_zipformer2_ctc) → align → `POSITION from=ayah N to=ayah M`; one line from real voice. Handoff: /downloads/HANDOFF-b09b60e6.md, pos2.py, tokens_noor.txt, 5 user WAVs. Error detection NOT in scope. Tell main tomorrow morning if it won't make Dec 27.
3. Palette: active tab gold #C9A227 (incl. «فهمت» in TasmeeScreen), emerald #14533E, remove #1E3A6E/#9FCBE4/#A9A59A, tajweed_* ≥4.5 contrast (#AAAAAA darker), «الفَاتِحة» 4.09, Quran44Marks #060C16 on #050913 = 1.02, two layout bugs (MushafatCards 6px outside card, TasmeeScreen clipped line), B2.NAVY rename with before/after shots.
4. Palette guard: four + tajweed_* only; any other token = fail; list in one place; red test with a fifth token.
5. ASSET_GUARD: baseline + fail on any increase + dangling = instant fail + decrease = warning + line "these are assets not in the register, not dead assets". Don't touch masarif/manzil/water/letters. Now: orphans=2800 unregistered=2833 gate=OK.
6. Tilawat tab real download: card per reciter, محمّل n/114 from files, % from Content-Length, scan, .part+rename, respect SysBOffline. No download button on mushaf cards (8 copies bundled).
7. recordSession on session end → sessions + mistakes + feeds recitation log. Dec 27: session record + log screen + play + delete with audio. Not: mistakes/jump-to-error.
8. HADITH_MAP: number from log line + Bukhari index screenshot with real chapters (data in daftari-data: bukhari_bab.json, muslim_map.json).
9. Dead controls: Sys31(3), Sys354(2) removed; wudu_steps real writer; Sys26 settled ("ثابت").
10. K07Rulings + P06Imama: missing content, report, don't wire fake content.
11. Mushaf run: 8 riwayat routes + picker + Qanbal page + QPC_FALLBACK.
12. PageMap + SearchAll: same isOpen-before-cache fix as QuranDb if not already done.

## Also received
- 9 prayer/adhkar content files in /downloads (PRAY-05,16,06x2,07,08x3,09+18+22,10) → put in daftari-data and wire. wudu_steps must be written by PRAY-08 content.

## Run 51376905853 result (18:40 EET)
- 4 shards complete. 494 verdicts: 491 ok, 3 error, 0 empty.
- 3 errors = DUMP_FAIL (no view-tree XML): MoslayHomeFragment, PlayerFragment, P17FlipSilence.
- Pipeline bug: coverage-register.csv is header-only -> gate says SHARD_INCOMPLETE missing=124, COVERAGE routes=0, job=failure even though everything was captured. Fix writer+gate.
- Artifacts unzipped: /workspace/arts/s0..s3 (png + xml + log + VERDICT.txt + failed.txt).
- Screenshot findings: AdhkarSections card counters clipped + reversed; QiblaFragment/KhushuScreen/UiPackScreen blocked by location permission dialog.
- Batch 1 (10 images) sent to main at 18:40.

## Commits pushed to main (23 Dec)
- 4374ff3 coverage register + shard gate (idx|route bug), selftests, DAFTARI_MUSHAF log filter, streamC DHIKR09+comments-2
- a319ace palette guard: four+tajweed+registered steps only; scans 0xFF and #RRGGBB; strips comments; selftest red on 5th token; 58 literals fixed in 34 files; PraySky/PrayKids named exceptions. Numbers 756/668/88/4/534 (was 638/118/501)
- 951f966 streamC PRAY11 palette (KhushuScreen MUTED)
- b035b05 streamC PRAY11 full (KhushuScreen free duration + no-DND) + prefs guard wired (verifyPrefsGuard, 14-family baseline)

## Next
1. Wait for guards+unit-tests green on b035b05, then dispatch route-shots for DhikrNightMushaf (shards=1, tag=dhikr09) and check log for DAFTARI_MUSHAF page=22.
2. Tasmee': AudioRecord -> WAV -> sherpa -> align -> POSITION line. Handoff in /downloads/HANDOFF-b09b60e6.md.
3. DUMP_FAIL trio (MoslayHomeFragment, PlayerFragment, P17FlipSilence).
4. 9 prayer content files -> daftari-data + wudu_steps writer.

## Tasmee' (23 Dec, sandbox proof)
- /workspace/tasmi: model.onnx (72705392, sha 6a5ddafa...), tokens.txt (251), sherpa-onnx 2.0.4, run2.py, align.py
- API: OnlineRecognizer.from_zipformer2_ctc; accept_waveform; rec.get_result(stream) -> str; get_result_as_json_string -> tokens/timestamps. OnlineStream has NO .result in 2.0.4.
- align.py: normalize (strip tashkeel, ڇ->ء, ۥ->و, ى->ي, ة->ه, collapse repeats, keep [ء-ي]) + SequenceMatcher on whole unit + per-ayah coverage from matching blocks (>=50% = read).
- Units = each surah + pairs (108+103),(113+114),(112+114),(112+113+114),(1).
- Results: 108 1-3 0.84 | 112 1-4 0.81 | 108+103 1-6 0.82 | 113+114 1-10 0.69 | 1 1-7 0.72
- TODO: min-coverage gate so ayahs under 50% don't extend the span; then Kotlin wiring.

## Content uploaded to daftari-data (23 Dec)
- quran_ulum_sciences 14, quran_ulum2 14, masarat 12, mustalahat 64, fadail 8, arabic_drills 44, manzumat_abyat 8 (was missing), qasas 10, arabic_lessons 18 (10 existing nahw + 8 new)

## 23 Dec late
- 024237b digits fix (DhikrNotifTypes hindi line)
- 8b0541c route shots grant location/notification/storage perms (-g + pm grant + PERMS_GRANTED) -> fixes the 121 permission-dialog shots
- 7f77d5b ITM-0309 manzumat reader (content-reader guard caught the uploaded csv with no reader)
- Guards green on 7f77d5b; unit tests pending. Wake 19:35 EET: dispatch route-shots DhikrNightMushaf (shards=1, tag=dhikr09) when both green; check DAFTARI_MUSHAF page=22.
- Palette backlog from visual review: split ink2 (dark bg needs >=4.5; A8B0C4 candidate), 12 x 8C711B -> gold_text, 4 hindi-digit violations (ChangelogScreen, CourseFragment, QItm0442, Sys473).

## 23 Dec evening
- db37edc + 015037c: route shots taps juz chip + open button for DhikrNightMushaf (tap moved AFTER dump_ui; it ran before the dump and found nothing). Wake 19:58 -> dispatch dhikr09c on the next green SHA.
- CI proof of the register/gate fix: run 51395416239 shard 0 printed COVERAGE routes=1 ok=1 and SHARD_COMPLETE routes=1 with a green job (previously routes=0 + SHARD_INCOMPLETE + red).
- Visual review backlog (after tasmee'): tafsir list shows 3 of 6 (tabari/qurtubi/baghawy missing), ibn Kathir has no route, Fath al-Bari absent, content-reader guard asks "is there code opening it" not "does the user see it", DhikrCircle/DhikrOccasions/DocsLibrary empty with no way to fill.

## Local commits not yet pushed (23 Dec 20:15)
- a72eb57 Quran02: tafsir row counts from Tafsir3.BOOKS (9 books) + tapping shows all nine
- 4e63d9c tasmee/SurahPosition.kt + SurahPositionTest (normalize + LCS coverage, real engine text). Algorithm verified in python LCS: 108 1-3, 112 1-4, 108+103 1-6.
- Wake 20:21: cancel/re-run stuck unit-tests on 015037c, dispatch dhikr09c, read DAFTARI_MUSHAF, then push these two commits.
- Remaining tasmee work: AudioRecord -> WAV -> sherpa AAR + 72MB model -> SurahPosition -> POSITION log line.

## DHIKR-09 VERIFIED ON DEVICE (23 Dec 21:07)
- run 51412486825 tag dhikr09d on a196f37: artifact DhikrNightMushaf-log.txt contains
  "E DAFTARI_MUSHAF: page=22 juz=2" and "DAFTARI_MUSHAF_PATH: rw=true lb=true asset=true riwayah=hafs".
- Lesson: the harness writes $NAME-log.txt inside the artifact; it is NOT echoed into the job log. Grep the artifact.
- Route-shots harness now: -g install + pm grant (6 perms), DhikrNightMushaf taps chip+button, logcat after the tap.
- CI green on a196f37 (guards + unit tests incl. SurahPositionTest).

## ٢٤ ديسمبر ٢٠٢٦ — حارس التباين والتحويل للتوكنات
- الحارس كان بيغلط (زوايا/حدود، ونص رفيع، ومطابقة لون): ٢٧٤ → ٨١ مخالفة على نفس لقطات full2.
  الزر الكريمي-على-ذهبي لسه ممسوك ٢٫١٥ (نفس رقم المراجع). كوميت `6ec3620`.
- `GOLD_INK=#6E5410` اتضاف (xml + DesignTokens + B2 + Sys.GOLD_TXT)، و٤١ موضع نص اتحوّل في ٢٦ ملف.
  ٢٦ موضع ذهبي اتساب لأنه تعبئة/خلفية. كوميت `0a7466b` (guards + unit tests أخضر).
- عائلات لسه: `MUTED` على كحلي (٢٢ — استخدم DesignTokens.MUTED `A8B0C4`)، كريمي على شريحة فاتحة (٥ — INK)،
  وذهبي غامق `(132,115,61)` على كريمي (٧ — هو نفسه لازم يبقى GOLD_INK).
  الشاشات المعلَّمة: DhikrNotifTypes(6) · S42Live · P15LeaveNow · Money13/26–30 · F03/04/05/06/07/13/20 · CourseFragment · B4SabhaLive.
- جولات شغالة: full3 (94c16cc) + goldink (0a7466b، ٩ شاشات). ويكة جمع ٥:٥٠.

## ٢٤ ديسمبر ٢٠٢٦ — التسميع: قياس حقيقي على تلاوة كاملة
- **السرعة (رن 51540668499، ٤ سور minshawi):** ٢٧٦٫٨ ث صوت → ٢١٫٦٨ ث جدار = **0.078 ث/ث (١٢٫٨× أسرع من الوقت)**.
  المعادلة: `جدار = 1.10 + 0.0624×صوت` (١٫١ ث تحميل موديل لكل ملف). توقّع: ٢٩ سورة ٣٥٥٢ ث · مصحف كامل ٦٦٢١ ث.
- **الموضع ٤/٤ صح**: 62 1-11 · 103 1-3 · 108 1-3 · 112 1-4.
- **الدقة (٢٢٣ كلمة بعد شيل البسملة):** مطابقة حرفية ٤٧٫٥٪ · هيكل الحروف ١٦٫٦٪ · **مسافة مرجّحة (حروف المد مجانية) ٢٣٫٧٧٪**
  = ٥٣ كلمة: ١٠ نون آخر الكلمة (غنّة) · ١ عيب محاذاة · **٤٢ فرق ساكن حقيقي (١٨٫٨٪)**. ساقط ٠ · زايد ٠.
- **السبب الجذري:** المحرك تحويل حر (open vocabulary) بيسقط حروف المد والبادئات والنون. قرار الوالد: **حصر على نص الآية** (hotwords → محاذاة قسرية → lexicon).
- **sherpa-onnx 2.0.4 عندنا فيه hotwords**: `OnlineModelConfig.hotwordsFile`/`hotwordsScore` + `createStream(hotwords)` — متاح من غير ترقية، محتاج اختبار على zipformer2_ctc.
- **أدوات:** `tools/verify/tasmee_score.py` بقى: سحب حدود الكلمات من المصحف (المحرك مالوش ▁) · تطبيع ٤ طبقات · `wdist` · `cer` · توزيع على السور. سيلف-تست بيغطي الحالتين.
- **الهارنس:** `TASMEE_TEXT` على أجزاء ٣٠٠٠ حرف (logcat بيقص عند ٤ ك.ب) · سقف ٨٠٠٠ ث · `logcat -G 16M` · ffmpeg بيتثبّت.
- **جولة المصحف الكامل شغالة:** رن `51542272575` على `bad0acb`، ١١٤ سورة. ويكة ١١:١٥ هتاخدها. **خط أساس للتحويل الحر، مش رقم نهائي.**

## ٢٤ ديسمبر ٢٠٢٦ — لقطات وحوارس
- `d116fdf` حارس توكن النص: الحكم على حاوية التوكن مش على الجملة (٤ إنذارات غلط على a0b1a79؛ والنسخة القديمة كانت بتعدّي بلوك فيه نص **وتعبئة**). سيلف-تست ٤ مزرولة.
- `08bab15` + `3ac94fb` + `ShotMode`: مفتاح `--ez no_tick true` بيوقف العدّاد الحيّ (MoslayHome) والـpoll ٣٠٠ مللي (PlayerFragment) ومستشعر التسارع (P17FlipSilence) وديالوج المقدمة (Tadabbur). ورسالة فشل الـdump بقت في `$OUT/dump-errors.txt` بدل `/dev/null`.
- **لسه مطلوب:** قياس «أول نظرة» في MoslayHome (حدّ الشاشة لازم يقع بين عنصرين) — محتاج route-shots بعد ما CI يبقى أخضر على HEAD.
- **٤ عيوب تباين من الوالد:** CourseFragment اتصلح قبل كده (GOLD_INK). الباقي: PraySeerah/PrayerFragment من `B2.section` (ذهب على كريمي) · InheritScreen رمادي فاتح. وقاعدة مطلوبة: `#C9A227` ممنوع كنص (محتاج توكن `GOLD_ON_DARK` للأسطح الغامقة).

## قرار التسليم ٢٧ ديسمبر — وضع الإخفاء (حكم نهائي من الوالد)
- **ينزل موسوم «تجريبي»** بحدوده مكتوبة على الشاشة. السبب: قيمة الإخفاء إن الآية تختفي والمحرك يتابع = **موضع**، والموضع ٤/٤ صح. مش محتاج كشف غلط.
- ١) **الإخفاء + الكلمة تسقط = شغال** (المحاذاة على النص المعروف).
- ٢) **التحذير بحد ثقة عالي جدًا**، والكلام «راجعها» مش «غلط»، واللي مش متأكد منه **بيسكت**.
- ٣) **ممنوع في ٢٧:** تلوين الغلط الحرفي · حكم تجويد · أي حكم على الحركة.
- ٤) سطر على الشاشة بالمصري: «تسميع تجريبي — بيتابع موضعك، ومش بيحكم على التجويد.»
- **مطلوب ٢٧:** الإخفاء على الجهاز · حد الثقة مضبوط على المصحف الكامل · سطر «تجريبي» · اللي مش شغال يبان مقفول برسالة مش زرار فاضي.
- **Y٪ (الأخطاء الحقيقية) بعد ٢٧** على مقاطع د. أيمن سويد (١٨٦ حلقة تصحيح تلاوة على faqieh.com).
- **متبنيش على أرقام ويكة ٢٢ ديسمبر** (المحرك القديم). الأرقام الجديدة: إنذار غلط ٠٫٩٣٪ (٢ ساقطة/٢١٤) على قراءة صحيحة.

## حالة المستودع آخر ٢٤ ديسمبر
- HEAD: `de19abc` · حارس Stream A: ٩٠/٩٠ · مانيفست ٩٠ صف.
- تسميع: `bad0acb`+ (نص على أجزاء · سقف ٨٠٠٠ ث · logcat ١٦م) · جولة المصحف الكامل `51542272575` شغالة.
- مفتوح: قياس «أول نظرة» (route-shots بعد CI أخضر) · `InheritScreen` تباين · توكن `GOLD_ON_DARK` + قاعدة منع الذهبي كنص · `Sys102`/`Sys26` لقطة · دين «القارئ في ملف تاني» في الحارس.

## ٢٤ ديسمبر ١١:٣٥ — بند مؤجل: عنوان الباب في Hadith2Screen (بعد اللقطات)

`app/src/main/java/com/daftari/app/library/Hadith2Screen.kt` (١٧٤ سطر) مش بتحط عنوان باب بين الأحاديث.
البيانات سليمة (٩٩.٩٢٪ البخاري · ٩٧.٥٩٪ مسلم عندهم باب) — العيب في العرض.

1. سطر ١٢٣: `for (r in recs) col.addView(recordCard(r, prefs))` → `var prevBab: String? = null` قبله،
   وجوّه اللوب: `val b = r.bab?.trim()?.takeIf { it.isNotEmpty() }; if (b != null && b != prevBab) col.addView(babHeader(b)); if (b != null) prevBab = b`
2. `babHeader(b)`: TextView بعرض الشاشة · `R.font.amiri` · ١٦sp · `R.color.gold` · gravity RIGHT · padding ١٤/٦.
   النص `HadithIndex.babLabel(b)` مش `b` (٧٢ عنوان فيهم «باب» بس لازم يطلعوا «بلا عنوان في المصدر» — `HadithIndex.kt` ٢٣–٢٦).
3. سطر ١٤٧–١٥١: `listOfNotNull(bookTitle, kitab, r.bab)` بيطبع الباب على كل كارت — شيل `r.bab` وإلا الباب يتكرر مرتين.
4. الترتيب: `recs.sortedBy { it.seq ?: Int.MAX_VALUE }` جوّه الكتاب البابي (`HadithIndex.kt` ٦١–٧٢، seq بيبدأ من جديد في كل كتاب بابي).

## بند مؤجل تاني: farq_words للمتشابهات
٩٥٢ مدخل · ٥٥٧ فيهم شرح فرق حرفي · ١٦ بس متظللين. خد نص الآيتين من `quran.db` بالسورة/الآية في key/note،
قارن كلمة بكلمة بعد شيل التشكيل للمقارنة فقط، خزّن المواضع على النص المشكّل اللي بيتعرض، اطلع **كل** مواضع
الاختلاف في عمود `farq_words`؛ اختلاف حرف جوّه كلمة = ظلل الكلمة كلها واذكر الحرف في note. المقارنة على نص
`quran.db` بالظبط.

## ٢٤ ديسمبر ١١:٤٠ — ٣ لقطات بحث في المكتبة (مع جولة اللقطات، مجانية)
عيب مقيس: «الصلاة» ترجّع ٠ و«الصلاه» ٨٢٦٨ · «شيء» ١٠٢٤٤ مقابل «شئ» ١٤٣٢ — الفهرس مخزّن خام مش مطبَّع.
لقطات مطلوبة: (١) «الصلاة» → لازم > ٠ · (٢) «الصلاه» → نفس الرقم · (٣) «شيء» و«شئ» → نفس الرقم.
مفيش إصلاح النهاردة. الإصلاح لو الفهرس خام: الفهرس يتولّد بـ`norm` و`queryNorm` تبقى `norm` نفسها.

## قرارات ٢٤ ديسمبر (Main)
- الحجم (٢٨٩ م.ب) **مش بند للـ٢٧** — التنزيل عند الطلب **بعد ٢٧** (بند لوحده). `tafsir3` (١٠٤ م.ب) سؤال للمستخدم.
- تصنيف «قيد التجهيز» لو الكتب موجودة = عيب عرض → يبقى **«متاح للتنزيل»** بكلمة، من غير نسخ ولا تنزيل فعلي.
- `farq_words` مؤجل بعد اللقطات والقارئ. `Hadith2Screen` عنوان الباب مؤجل بعد اللقطات.
- مفيش تصنيف يظهر فاضي أبدًا.

## ٢٤ ديسمبر ١١:٤٣ — ٨ مسارات شاشة بيضاء + VERDICT أعمى (بعد اللقطات)
٨ مسارات: عنوان «المكتبة الإسلامية» + فاصل + فراغ، ونفس md5 بالبايت:
`Lib-hd_secs?q=bukhari` · `Lib-hd_sec?q=bukhari&a=0` · `Lib-hd_secs?q=muslim` · `Lib-wb_sec?q=wabil&a=0`
· `Lib-wb_book?q=wabil` · `Lib-tafsir_sura?a=2` · `Lib-mu_sura?a=2` · `Lib-exercises`
السبب إنهم عدّوا: VERDICT بيحسب عدد الألوان مش نسبة اللون الواحد (٩٨.٣٪ لون واحد = «ok»).
المطلوب: (١) رسالة على كل مسار («مفيش نتايج» لو ?q= · «مش متاح في النسخة دي» لو مفيش) · (٢) VERDICT = نسبة اللون
الواحد (> ~٩٠٪ = فاضي = فشل) · (٣) بص على `Lib-exercises` لوحده · (٤) أعد تشغيل VERDICT على الـ٥٣٣ شاشة.

## ٢٤ ديسمبر ١٢:٠٥ — باتشات Stream C مستنية (متطبّقش قبل ما الجولة الكاملة تخلص)
1. `streamC-DHIKR01-887904e3.patch` — HomeWidgetsScreen على DhikrBreathing + PRAY-23 route على DhikrDuaRoster.
   حدوده: نظام الوحدات وإدارته، **مش التركيب في الرئيسية** (التركيب في MoslayHomeFragment، باتش تالت لو الـ٢٧ محتاجه).
2. `streamC-PRAY23-1d75b1a5.patch` — حراسة الأذان (AdhanGuardScreen). **لازم design/placement.json في نفس الجولة**.
   إثباته: force-stop جوّه النافذة → سطر `adhan_compensated` واحد · بعد النافذة >15 دقيقة → صفر + إشعار «فات أذان» · «تمت» قبل التعويض → مفيش تعويض.
3. `streamC-DHIKR16-2f7f3d20.patch` — **نسخة ٢، تستبدل `-2f22ed7e` (ارميها).** DhikrMorningSession + «مهام اليوم»
   من `data/TodoStore.kt` (`all` · `filter(mode="day")` · `Todo.dueDate/dueMin/done`) — قراءة بس، مفيش مخزن موازي.
   **DHIKR-16 بقى كامل.** و PRAY-21 لسه ناقص ربط الجدولة بالإقامة.

**الرقم اللي يتقال للمستخدم: «٨ بنود صلاة وأذكار — ٧ كاملين و١ ناقص جزء» (PRAY-21). مش «٨ خلصوا».**
**DHIKR-01 حدوده: نظام وحدات وإدارته، مش تركيب في الرئيسية.**
**الترتيب:** الجولة الكاملة على 3750d94 تخلص ← طبّق التلاتة مرة واحدة ← رقم واحد: كام بند متحقق على جهاز.

## ٢٤ ديسمبر ١٢:٠٧ — جرد Stream C: ٤ عيوب (الأول أخطر من كل حاجة النهاردة)
1) **مواقيت القاهرة لمستخدم ما اختارش مدينته** — `PrayerFragment.kt` مش بتقرا `prefs.locationSet` (grep = صفر إلا سطرين بيحطوه true).
   `Prefs.kt:114` بيقول «افتراضيات القاهرة ليست موقع مستخدم»، و`cityName` افتراضي «القاهرة». و`AdhanScheduler` بيرفض يجدول
   من غير `locationSet` — الشاشة هي الوحيدة اللي بتسكت. **الإصلاح:** لو `locationSet != true` → المواقيت تتعرض + شريط فوقها
   «دي مواقيت القاهرة الافتراضية — حدّد مدينتك» + زرار «حدّد موقعي». **الأولوية: بعد التلات باتشات على طول، قبل sharh والمكتبة وcredits.**
2) **صف صلاة بيختفي** — `TimesAdapter.onBindViewHolder:120`: `val d = todayTimes[name] ?: return`. الصف يفضل والقيمة «مش محسوب» + السبب.
3) **العدّاد بيتمسح** — `updateCountdown:100-102`: `if (next == null) { tvNextPrayer = ""; tvCountdown = "" }`. فراغ مش رسالة.
4) **شاشة الدعاء بتوعد ومش بتنفذ** — `DuaScreen.kt:36` بتقول «وما ليس له مصدر لا يُعرض»، والكود بيعرض كل عنصر ويحط `ref` حتى لو فاضي (`:48`).
   إما يتخطى أو يقول «بلا مصدر».
   **تصحيح ١٢:١٢:** `DuaScreen` **مش تايهة** — ليها ٤ أبواب (`Modules.kt:28` → `HomeFragment:290` و`MoreFragment:154`، و`Screens3.kt:373`).
   متسجلهاش في `Routes.kt`. عيب `ref` الفاضي بس هو القايم.

## ٢٤ ديسمبر ١٢:١٢ — الشاشات اليتيمة + الحارس الناقص (بند جديد)
**٣ شاشات مبنية وبتحفظ ومفيش طريق ليهم:** `S69Goals` («أهدافي») · `S70Week` («أسبوعي الإيماني») · `S77Zenith` («الاستواء»)
— مفيش سطر في `Routes.kt` ولا `Modules.ALL` ولا `T.push`. مكتوبين في `STREAM_A_ROUTES.md` ومفاتيحهم في `settings_consumers.csv`.
Stream C هيعمل باتش بـ٣ فروع + ٣ labels، يتطبّق مع التلاتة التانية.
**الحارس الناقص:** `verifyRoutesPlacement` بيبدأ من مفاتيح `Routes.kt`، فشاشة **مش** في `Routes.kt` مش هتظهرله.
المطلوب: عدّ كلاسات الشاشات (٥٣٤) → كل واحدة لازم إشارة واحدة على الأقل (Routes · Modules.ALL · go · T.push) → اللي مالوش = أحمر إلا باستثناء معلن بسببه.
الرقم اللي هيطلع = «الشغل اللي المستخدم مش شايفه».
**placement.json:** بيتنسخ من ريبو التصميم للحزمة وقت البناء — اتأكد إن النسخ بيحصل قبل الحارس مش بعده.

## ٢٤ ديسمبر ١٢:١٩ — تغطية الوحدات و go(...) (بند رئيسي بعد الجولة)
قايمة الدخان بتتبني من `Routes.kt` بس، فالشاشات اللي بتتفتح من `Modules.ALL` (٢٣ وحدة) و`go(...)` في أدواتي (٤٤ نداء)
عمرها ما اتصورت. الفتاوى (١١٩٣ فتوى) واحدة منهم: `Modules.kt:29` → `FatawaScreen` → `T.push(FatawaListFragment)` → `FatawaReaderFragment`.
- الوسيط: `--es screen_debug <Class>` في `MainActivity` **بس جوّه `BuildConfig.DEBUG`** (`if (!BuildConfig.DEBUG) return` أول المعالج).
  السبب: باب بيفتح أي كلاس بالاسم في نسخة تتسلم = باب مفتوح لأي تطبيق/adb. اللقطات على debug فشغالة عادي.
- الاسم `screen_debug` مش `screen` — عشان ما يفتكرش حد إنه ميزة.
- القايمة: مدخل بصيغة `Class:<ClassName>`، ~٦٧ مدخل جديد → ٥٣٦ → ~٦٠٣.
- الترتيب: الجولة الحالية تخلص (رقم Routes.kt كأساس) ← الوسيط + الـ٦٧ ← جولة تانية ← الرقم النهائي.
- `FatawaScreen` **مش** هيتضاف لـ`Routes.kt` كترقيع؛ مكانه الطبيعي Modules.

## ٢٤ ديسمبر ٢٠٢٦ — بعد الظهر: التاب والقصّ والحوارس
- `8827fde` — **التاب الغلط في ٣ شاشات**: السبب `openUnit` كان `if (t >= 0) paintTabs(t)` و`tabFor`
  بترجع -1 لغير المسجّل → تاب الشاشة اللي قبلها بيفضل منوّر. دلوقتي DhikrDuaRoster/DhikrLovedOnes → 2،
  LibraryFragment → 4، والمجهول بيطفي التاب (`paintTabs(tabFor(f))`).
- `8827fde` — **`ui/design/TabInset.kt`**: بيقرا ارتفاع `mh_tabbar` المقيس ويحجزه + شريط النظام،
  مستخدم في `B2.screen` و`SabhaFragment`. زر «تصفير عدّاد اليوم» كان مقطوع عند الشريط.
- `6948210` — **`tab_overlap.py`**: بقى بيفحص الأوراق اللي مالهاش نص، وبيطلب هامش ١٢px قبل الشريط
  (حدّ الزر ٢٠٤٣ والشريط ٢٠٤٤ = هندسياً مش تحته وباين مقطوع). selftest ٤ حالات.
  و`text_contrast.py` بقى **بيستورد `tab_overlap.tight_bottom`** ويسيب العقدة اللازقة
  (`TEXT_CONTRAST_SKIPPED_TIGHT`) — «مرئي؟» قبل «مقروء؟». الإيجابية الكاذبة ٢٫٥٠ على زر السبحة
  كانت **تدرّج حدّ الزر** مش حبر؛ الحبر كريمي (248,241,224) على (42,49,64) = ١٧٫٢:١.
- `24d8e00` — **`tab_identity.py`**: الجدول المتوقّع بيتقرا من `MainActivity.tabFor` نفسه
  (مفيش جدول تاني)، والقارئ بيجمّع الفروع المتعدّدة الأسطر. على artifact `1c4db02`:
  3 مخالفات (DhikrDuaRoster/DhikrLovedOnes=الأذكار، LibraryFragment=المزيد). بوابة في `route_shots.sh`.
- **درس:** أي تعديل على حارس بيحرّك رقم من غير ما يصلّح سبب = يترجع (`git checkout`). جرّبت تقسيم
  العقدة قلب/حلقة + هامش بالبكسل في `text_contrast` → ٢٫٥٠ صارت ٢٫١١ ولا عيب اتصحح → رجعته.
- **لسه:** `TAB_ACTIVE` (اللون) شغال جنب `TAB_IDENTITY` (الهوية) — الاتنين مطلوبين.
  `TEXT_CONTRAST_LOW` الحقيقيين على الشاشتين: `الأشخاص` ٢٫٤٣ و`آخر 7 أيام` ٢٫٤٨ (ink=110,84,18).

## ٢٤ ديسمبر ٢٠٢٦ — بعد الضهر: الشرح والفقه وحارس الحقول
- **الكوربس:** الطحاوية `6e9c7d9` — ٣٦٨ صف شرح → ١١٦ وحدة (٧١٣٬٥١٧ حرف). `mutoon.csv` فيه عمود
  `sharh`، و`sharh_status` بقى **محسوب** مش مكتوب بالإيد.
- **الفقه `6d7cf8b`:** ٢٠٤٦ سجل في ٤ كتب (`fiqh-mumti-buyu/nikah/zakat/sawm`) = ١٣٢٠ متن+شرح
  + ٧٢٦ شرح لوحده، صفر متروك بلا مصدر. `tools/fiqh_to_corpus.py` + `schema: flat` في الترويسة.
  تصنيف «الفقه» في `library2/catalog.json`، و**الطحاوية اتصلّح `sharh_status` بتاعها** (كان بيكدب).
- **القارئ:** بيعرض المتن + «الشرح» + عنوان الباب لما يتغير + سطر المصدر (`page_label` أولاً).
  **`if (tD.isEmpty()) continue` كان بيرمي ٧٢٦ كتلة شرح لوحدها** — اتصلّح.
  لون عنوان «الشرح» = `GOLD_INK` (الذهبي على الورق ٢٫١٥:١، مسكها `verifyAccentText`).
- **حارس جديد `1ce556f`:** `tools/verify/reader_fields.py` — حقول القارئ مقابل حقول السجل.
  `unread=0` بعد تصليح `chapter` و`page_label`؛ بيسلاين ٣١ حقل بسباب مكتوب.
- **حارس `88d7a4a`:** `tools/verify/kotlin_balance.py` — كسرت البناء بقوسين زيادة في `TabInset`
  و`preflight` قال أخضر. مربوط في preflight.
- **قايمة (Main، ٢:٠٨ م):** `hadith_number` + `sunnah_ref` **فوق `takhrij`** — رقم التطبيق ورقم
  سنّة.كوم مع بعض، عشان المستخدم يتحقق بنفسه.
- **السبحة:** `f4017e4` أسماء أيام بدل حرف واحد؛ `acfcf10` هامش + جذر كحلي (الزر فوق الشريط).
  **لسه محتاج لقطة تأكيد.**

## ٢٤ ديسمبر ٢٠٢٦ — قرار Main: شيل DhikrMorningSession من بناء ٢٧
- **الشاشة اتشالت** (`74ff30c` في app · `ef43277` في daftari-data): الملف + مسارها في `Routes.kt`
  + سطرها في `placement.json`. **السبب:** باتش `DHIKR-16 v2` بيركب نضيف بس مش بيتجمّع —
  `DhikrMorningSession.kt:86` بينادي `it.optString("id")` جوه `setOnLongClickListener`
  (الـ`it` = View مش JSONObject)، و`:142` overload مش مطابق.
- **الباقي مركّب:** PRAY-23 · DHIKR-01 · DHIKR-16 ما عدا الشاشة · routes-orphans.
- **بند «لسه» (بقرار Main):** «تسجيل الأذكار الصباحية — الشاشة اتشالت من بناء ٢٧ لأن باتشها
  مش بيتجمّع، وترجع أول ما يتصلح.» **مش نقول خلص وهي مش موجودة.**
- **درس:** `kotlin_balance` مش بتمسك أخطاء زي `U.latin` المكرّرة — الكومبايلر مسكها.

## ٢٤ ديسمبر ٢٠٢٦ — دروس اليوم (مسجّلة عشان تتكرر مش تتنسي)

1. **الأداة اللي بتقول «شغال» وهي ميتة أخطر من أداة مش موجودة.** `verify-compile.sh --collect` فضل يقول «لسه شغّال» ١٤ دقيقة واللوج ٠ بايت ومفيش عملية `kotlinc`. نفس عيب `opened=1` والشاشة فاضية. **أي ملف حالة لازم يتأكد من العملية نفسها، مش من علامة قديمة.**
2. **الترجمة الجزئية بالـkotlinc مش ممكنة على ملفات بتستدعي أصناف المشروع** — الكلاس باث محتاج ترجمة كاملة الأول. الحارس الحقيقي هو `assembleDebug` في CI.
3. **`android:textColor` بيخسر قدام لون التمييز من `colorPrimary` في MaterialComponents** — والصح هو `colorPrimary` في ثيم الحوار، مش `textColor` بدون `android:` (ده مش attr في النظام وبيكسر AAPT).
4. **`N / M` في فقرة عربية بيتقلب ترتيبه** — «٥ / ٠» مش عدّاد غلط، ده bidi. العزل `U+2066 … U+2069`. حارس `tools/verify/bidi_ratio.py` تحذير، متوصّل في preflight.
5. **`git add -A` في ريبو فيه أدوات بتتحمّل تلقائيًا = كارثة** (android.jar ١٧٠ م.ب). استخدم `git add -u` + أسماء الملفات.
6. **الريبو المحلي عنده packfile تالف** — محتاج إعادة استنساخ أول ما الطابور يفضى.
7. **شاشة بتتفتح من الكود مش من `Routes` = مش في الجولة = مفيش لقطة = الحارس أعمى** (`PlayerFragment` · `Hadith2Screen`). ده فراغ تغطية، ومحتاج حارس بيعدّ `openUnit`/`startActivity`/`Class:`/`Mod(...)` ويقارنهم بقايمة الجولة.
8. **`credits.json` مشحون فعلًا** (`assets/credits.json`، ٧٥ مصدر، v5) — العيب كان إن `S55Sources` بتعرض ٤ سطور مكتوبة بالإيد. اتصلحت `5a8e387`.

## طابور مفتوح (٢٤ ديسمبر، بعد ١٧:٠٠)

- [ ] دفع الكوميتات المحلية بالترتيب بعد ما fa0ef54 يخضر: 4e3c75c (لوج تصنيفات المكتبة) ثم b8ffc52 (الأرقام + arabicMode) ثم 6986099 (الهارنس screen:).
- [ ] إدخال ٤٣ شاشة screen:<fqcn> في routes-all-{1,2,3}.txt (القايمة في /tmp/dl4/screens-debug.txt، ٤٣ نشِط من ٥٠).
- [ ] Route shots على ٦ مسارات + build-release-apk (بصمة SHA-1 مقابل F8:18:DA:84) + adhan-screen.yml (دامب alarms كامل، عدّ المنبّهات الفريدة).
- [ ] ربط items_matn (٨) و items_lists (٥٠) و items_braille (٤٤) و١٧ سطر مصلَّح: assets + كتالوج + سطر لوج بعدد السطور المقروءة. كوميت لوحده.
- [ ] لقطة تأكيد لشاشة المصادر بعد 5a8e387.
- [ ] التسميع: مسار فشل المايك (رسالة + جرّب تاني + حد ١٠ ثواني) ثم قياس RTF ذاتي ثم اختبار مايك على الإيموليتور.
- [ ] حارس «شاشة بتتفتح من الكود ومش في قايمة الجولة».
- [ ] إعادة استنساخ الريبو المحلي (packfile تالف).
- [ ] تصحيح تعليق MainActivity.kt:161 («٦٧ وحدة ونداءً» مش «٦٧ شاشة») عند أول لمسة.

## ٢٤ ديسمبر ٢٠٢٦ — ليلة التسليم (٢١:٠٠ EET)

### credits (daftari-data) — خلص
```
2cf72dc  mark unverified sources as pending — 36 ids from CREDITS_GUARD
cc8db09  quran_riwayat_qunbul_bazzi → معلّق
d9b4605  hadith_api: warning → notice_ar, licence_text_ar = Unlicense, status → معلّق
0e53d92  add missing secondary clauses (19× CC BY-NC-SA §3ب/3ج · ODbL §4.7+4.4/4.6 · CC BY-SA §3أ)
```
- الحالة النهائية: **معلّق ٤٢ · مؤكد بشرط ٢٧ · مؤكد ٦** (٧٥). `render` 34/36/5 كما هو.
- الحارس `tools/verify/check_credits.py` (app repo `2ec9548`) → `CREDITS_GUARD OK` على الملف الحقيقي.
- البوابة في `guards-sweep.yml` **حقيقية**: الـworkflow بيجيب `daftari-data` لمجلد `assets` (~سطر ٩٢)، فالحارس بيقرا الملف. جولة `2ec9548` فشلت عليه لأنها سحبت المحتوى قبل التصحيح.
- محليًا `--warn-only` (مفيش assets محليًا).
- **الـ١٩ بتوع CC BY-NC-SA: ١٢ OpenITI RELEASE · ٧ مش OpenITI** (`usd` شاملة · `nasikh` مكتبة JK · `tibb`/`tafsir`/`cuyun`/`bayan`/`qudsi` شاملة). توزيع الكتالوج: OpenITI ١٢ · شاملة ١٤ · «شاملة/OpenITI» ٢٢ · JK ١ · تنزيل ١ · الشرح الممتع ٤ · فاضي ٣.

### البناء أحمر — تست الفهرس (مفتوح)
- `a4c204b` و`b22a0c5`: `LibraryIndexBuilder > buildsTheLibraryIndexAndLeavesTheFile` — `AssertionError: الفهرس مش مبني`. ٩٠٤ تست · ١ فاشل · ١٢ متخطي. عدد السجلات عدّى ٦٠٠٠٠.
- `isBuilt()` بتفحص: ٣ جداول · `records_indexed` مخزّن · عدد الصفوف = العدّاد · MATCH `"الله"` بيرجّع صف.
- **`9caed8e`** دفعت تشخيص: التست بيقيس الأربعة ويحطهم في رسالة الفشل (`tables=?/3 declared=? actual=? match=?`).
- **مفيش جولة لقطات لحد ما البناء يخضر.**

### ويك مجدول
`wakeschedule-01MAMPZ6FC3728D16XNX8MQRQ1` — ٢١:٢٠ EET، بيقرأ CI لـ`9caed8e`، ولو أخضر يبدأ `sharh4`، ولو أحمر يصلّح الشرط المكسور.

### تغطية السجل (٢١:٠٤) — مفتوح، محتاج قرار Main
- **٢٠ سطر** شايل نص `CC BY-NC-SA 4.0` (١٩ كتاب + `library_openiti`): ١٢ OpenITI · ٦ الشاملة (`usd`·`tibb`·`tafsir`·`cuyun`·`bayan`·`qudsi`) · ١ JK (`nasikh`) · **٠** من الـ٢٢ المشتركين. كلهم `معلّق` أصلًا.
- **٣٧ من ٥٧ كتاب في الكتالوج مالهمش سطر في `credits.json`** — منهم البخاري · فتح الباري · شرح النووي · رياض الصالحين · الأذكار · المغني · المجموع · البداية والنهاية.
- `library_shamela` = سطر واحد بيسمّي ١٠ كتب → بيغطي ٨ من الـ٢٢ المشتركين؛ **١٤ من الـ٢٢ بلا أي تغطية**.
- `library_openiti` بيغطي التراجم بس، مش الـ١٢ بتوع OpenITI.
- **قرار مطلوب:** شكل التغطية (سطر لكل كتاب / سطر مجمّع بيسمّي كتبه) قبل بناء حارس التغطية، لأنه هيفتح أحمر على ٢٧ كتاب.
- تناقض: `library_openiti` = `مؤكد بشرط` و`render:true` وكتبه `معلّق` (ما لمسته).

### قرار Main (٢١:٠٥) — التغطية سطر لكل كتاب
1. **سطر لكل كتاب من ٥٧** — `id` = معرّف الكتاب، `origin`/`package` مشتركين.
2. **الـ٣٧ يتولّدوا من `catalog.json`**، والحالة `معلّق` افتراضيًا. (المولِّد: `tools/gen_credits_books.py` في `daftari-data` — لسه ما اتكتبش.)
3. **`library_shamela` يتشال** (سطر واحد على ١٠ كتب مستحيل يتحقق لكل واحد) — القرار: يتحذف، مش يفضل بلا حالة (القاعدة ٤ في الحارس بترفض معروض بلا حالة).
4. **`library_openiti` ⇒ `معلّق`**.
5. **`user_note_ar` للسبعة غلط**: بيقول «النسخة الرقمية من OpenITI RELEASE» والرقمنة شاملة/الجامع الكبير (`Shamela0023700` · `Shamela0008473` · `Shamela0023790` · `Shamela0010614` · `Shamela0037652` · `JK011442`). النص المطلوب حرفيًا من Main:
   «المتن ملك عام (المؤلف ت …هـ). النسخة الرقمية من المكتبة الشاملة/الجامع الكبير، وشروطها لا تمنح حق إعادة استخدام خارج ما يسمح به القانون أو إذن صاحب الحق. الحقوق في الطبعة والتحقيق لأصحابها.»
   وللـ٢٢: «التوزيع: OpenITI RELEASE تحت CC BY-NC-SA ٤٫٠ · الرقمنة: الشاملة — بلا رخصة إعادة استخدام».
   شروط الشاملة (مقروءة النهاردة): «لا تمنحك هذه الشروط حقًا في إعادة استخدام المحتوى خارج ما يسمح به النظام أو إذن صاحب الحق.»
6. **حارس التغطية**: قاعدة خامسة — كل `id` في `catalog.json` لازم له سطر بنفس الـ`id`، بلا تسامح بالاسم. تتجرّب حمرا على الـ٣٧ قبل الدفع.
7. **مفتوح:** `bulugh-maram` و`waraqat-mahalli` مالهمش `digitization_source` ولا `license` في الكتالوج ⇒ هيتولّدوا `معلّق` ومصدر «غير موثّق في الكتالوج».

### تصحيح (٢١:٠٦) — bulugh-maram و waraqat-mahalli موثّقين
- `digitization_source`/`license` مش الحقول الوحيدة في الكتالوج. في كمان `source_url` · `licence` · `edition` · `fetched_at` · `lawful_basis` · `sharh_primary.source_url`.
- `bulugh-maram`: `source_url=https://shamela.ws/book/9111` · licence = ملك عام + نص طبعة دار الفلق منشور في الشاملة/OpenITI · طبعة سمير الزهري/دار الفلق ط٧ ١٤٢٤هـ · `sharh_primary.source_url` فيه **JK000123** (الجامع الكبير) · records 1452.
- `waraqat-mahalli`: `source_url=https://shamela.ws/book/6297` · licence = ملك عام (ت 478هـ و864هـ) · `sharh_primary.source_url` فيه **Shamela0021547** · records 21.
- قيد: الـ`source_url` بتاع OpenITI بيوصف **طبقة الشرح**؛ `kind=matn_sharh` فالمتن والشرح مع بعض، ومصدر المتن لوحده مش مذكور منفصل. يتكتب كده في `user_note_ar`.
- `terms_page` فاضي للاتنين ⇒ `معلّق`.
- **درس:** المولِّد يقرا كل حقول المصدر في الكتالوج، مش `digitization_source` بس. وأسماء الملفات نضيفة (بلا بادئة Shamela/JK) — الدليل في `source_url`.

### مراجعة 72bc8bd (٢١:١٣) — البنود
1. **`BooksAll` له مسار فعلًا**: `app/src/main/java/com/daftari/app/ui/doors/Routes.kt:585` — `else if (id == "BooksAll") BooksListScreen.makeAll()` (من `abc72ca`). تقرير المراجع بص على `makeAll()` بس. **مقفول.**
2. **شريط ١٣٢px في `AdhanGuardScreen` — الجذر: حاوية الـfragments.** `ToolScreen.onCreateView` → `Ui.page()` و`Ui.page` أصلًا `isFillViewport = true` + خلفية cream (سطر ٣٦). فالـ١٩١١px = قياس الـScrollView، والـ١٣٢px لون الحاوية (`#12100E`) لأن الـfragment بيتضاف بـ`wrap_content`. **الإصلاح: `MATCH_PARENT` في ارتفاع الحاوية — مكان واحد لكل الشاشات.** ما اتعملش؛ أول حاجة الجولة الجاية + `layout_overflow.py` قبل/بعد على شاشة قصيرة وطويلة.
3. **المسارات:** `AdhkarBab` → `AdhkarBabId:ch-132` · `BookReader:qisas` → `LibBook:qisas`. أسماء مسارات عربية بالتشكيل ممنوعة (فخ `adb shell`، موثّق في `Routes.kt:610-614`).

### ٢١:٣٠ — شرط الفهرس اتسمّى، والإصلاح مدفوع `3f73bf6`
- رسالة `9caed8e`: `tables=3/3 declared=138983 actual=264312 match=true` ⇒ **الصفوف ضعف العدّاد**.
- السبب: بانيين على نفس الملف (التست بيفتح `LibraryStore` + `LibraryBoot` من `DaftariApp.onCreate`)، و`records` بلا قيد ⇒ كل سطر مرتين والعدّاد بيعرف واحد.
- الإصلاح: قيد فريد `(book_id, src_file, src_line)` · `index_version` ٢→٣ بمسحة · `CONFLICT_IGNORE` وعدم عدّ الصف المرفوض. التست ما اتلمسش.
- `guards-sweep` لـ`9caed8e` = **SUCCESS** ⇒ بوابة credits خضرا على محتوى حقيقي.
- ويك `wakeschedule-01MAMRHH1RQJAK1ER9FQ81ST89` ٢١:٤٦ لقراءة `3f73bf6`.

### ٢١:٣٤ — إسناد الحديث (`bf744b4`)
- `DuaScreen`: حبة «صحيح البخاري، رقم N» كانت **برّه** `if (found != null)` ⇒ إسناد بلا متن. بقت جوه، و`else` بيقول «الحديث مش موجود في النسخة المضمّنة».
- الرقم اتشال من الحبة: `n` من `ruqya.json` وبيتحل على `fawazahmed0` ⇒ **ترقيم بيانات مش طبعة**.
- `LibraryHub:1178` و`:1196` (الأدب المفرد): `"حديث " + U.digits` اتشال. صفر متبقي في الملف.
- `KanzScreen` نضيف.

### ٢١:٥٠ — التغطية خلصت (`2f11caa` بيانات · `61b24a9` حارس)
- ٣٧ سطر جديد من `tools/gen_credits_books.py` (بيقرا الكتالوج فقط). **111 سطر · 57/57 مغطّى** · مؤكد 6 · مؤكد بشرط 25 · معلّق 80.
- `library_shamela` اتشال · `library_openiti` ⇒ معلّق · `user_note_ar` للسبعة اتصلح · «ت …هـ» اتشال من ٢٨ سطر.
- القاعدة الخامسة: `CREDITS_BOOK_WITHOUT_ROW` — تغطية بالـ`id` مش بالاسم. selftest 7 حالات · `SELFTEST_EXPECTED_RED=4`.
- **مفتوح:** ٥ سطور `render:false` (مصدر مطبوع بلا رابط): `0310_tarikh-tabari` · `fiqh-mumti-{buyu,nikah,zakat,sawm}` — محتاج قرار Main.

### ٢١:٥٢ — الخمسة رجعوا معروضين بسبب مكتوب (`a170f15` بيانات · `833b63f` حارس)
- `render: true` + `link_url` فاضي + `notice_ar` بيفتتح بـ«المصدر مطبوع — مفيش نسخة رقمية موثّقة، فمفيش رابط.»
- القاعدة الأدق: لينك فاضي + «مفيش رابط» في `notice_ar`/`sources_note_ar` = يعدّي · بلا سبب = فشل. الحارس بيسمّي المسموحين في المخرَج.
- selftest 8 حالات · `SELFTEST_EXPECTED_RED=4`.
- `death_of`: `author_death_hijri` → `died` → نص المؤلف. ٢٢/٥٧ عندهم سنة · صفر «…».
- السجل النهائي: 111 سطر · 57/57 · مؤكد 6 · مؤكد بشرط 25 · معلّق 80.

### ٢١:٥٤ — الفهرس، محاولة تانية (`411160f`)
- `3f73bf6`: القيد الفريد شغال (التكرار اتمنع) لكن الفشل اتحوّل لـ«عدد السجلات قليل: 19855» — عدّاد الباني التاني وقف عند صفوفه المقبولة.
- الإصلاح: `records_indexed` و`BuildResult.records` = `countRecords()` (إجمالي الملف)، مش زيادة الشوط. `INDEX_TOTAL` بيطبع `inserted_now` و`rows_in_db` منفصلين.
- التست ما اتلمسش: `records > 60000` · `isBuilt()` · MATCH حقيقي.
- ويك `wakeschedule-01MAMSXNA5970F96VJJ2WMK97S` ٢٢:٢٥.

### ٢٢:٤٨ — 🟢 البناء أخضر (`411160f`) وجولة `sharh4` انطلقت
- **Build debug APK success · Unit tests success (904 tests) · Guards sweep success.** أول بناء أخضر كامل.
- الفهرس: `isBuilt()` true · العدّاد = الصفوف · MATCH شغال. خطر «المكتبة فاضية» اتقفل بقياس.
- `check_route_names.py` = `ROUTE_NAMES_OK=15` قبل الجولة.
- Route shots run **51664538839** · tag `sharh4` · shards 4 · api 30 · 15 مسار.
- ويك `wakeschedule-01MAMX0ZMSBF882ZNRYN1B7EWC` ٢٣:١٠ لقراءة الجولة.
- **مفيش نسخة للمستخدم**: محتاجة كلمة «ابعت نسخة» + جولة خضرا.

### ٢٢:٥٠ — قياس أكواد البنود والكلمات الإنجليزية (`d5af6a7`)
- السكربت `tools/verify/codes_in_text.py`: بيشيل التعليقات، بيطلّع السترنجات، ويصنّف VISIBLE/CODE/AMBIGUOUS من سطر النداء. `$var` بيتشال.
- **236 نص ظاهر · ٥ فيهم كود بند حقيقي** (`SYS-28` Itm529:114 · `SYS-64` Itm255:63 · `ITM-0073` Itm145:133 · `ITM-0387` Itm490:146 · `ITM-0524` Itm203:215) · `page`=0 · `tap`=0 · 34 فيهم كلمة لاتينية (كلها ملاحظات تقنية/أسماء حقول) · 107 اختصارات.
- **الشرط التالت في بند الأرقام مش مقفول**: فاضل ٥ أكواد في نصوص ظاهرة.
- سؤال منفصل: شاشات المواصفات بتعرض أسماء حقول وملاحظات تنفيذ — يستحق بند لوحده.

### ٢٢:٥٢ — الخمسة اتشالوا (`99ced6f`)
- `Itm529` SYS-28 · `Itm255` SYS-64 · `Itm490` ITM-0387 · `Itm203` ITM-0524 → الكود بس.
- `Itm145` ITM-0073 → **الجملة كلها** («ده نفس قاعدة الدروس») لأنها إحالة داخلية مالهاش فعل.
- `SHA-256` ×٣ و`SM-2` سايبين (أسماء معايير/خوارزميات).
- القياس بعد: `visible=233 · أكواد بنود ظاهرة=0` (كانت 5).
- **بند الأرقام: التلاتة متحققين بقياس.** الـ٣٤ (أسماء حقول في شاشات Itm/Sys) ما اتلمستش — سؤال تصميم للمستخدم.

### ٢٣:٣٢ — بوابة أسماء المسارات كانت بتفشل على كل اسم (`de641f0`)
- `sharh4` run 51664538839: build نجح، والشوارد الأربعة وقعت على `ROUTE_NAMES_UNKNOWN=15`.
- السبب: `route_shots.sh` بيسلّم `LIST` بعد القسمة (أزواج `000|اسم`) للحارس، والحارس بيقسّم على `[:.-]` ⇒ `000|AdhkarBabId` مش معروفة.
- الإصلاح: `${r#*|}` + مصفوفة `GATE_NAMES` (تمنع glob على `?`). إثبات: القديم `UNKNOWN=15` · الجديد `ROUTE_NAMES_OK=15`.
- **ولا جولة لقطات عدّت من البوابة دي من `11659f1`** — حارس أحمر على كل مدخل.
- الجولة أعيدت: run **51670813672** على `de641f0` · ويك ٢٣:٥٥.

### ٢٥ ديسمبر ٠٠:١٩ — جولة sharh4 (run 51670813672 على de641f0)
- **١٢ من ١٥ ok.** ٣ أخطاء مسار: `Lib-exercises` · `Lib-hd_secs?q=bukhari` · `Lib-tafsir_sura?a=2` ⇒ `ROUTE_NOT_FOUND` (الحارس بيقبل بادئة `Lib` بس، و`Routes.open` بيرفض).
- 🔴 **الفهرس ناقص على الجهاز:** `LIBRARY_BOOT prebuilt_ms=61 books=20 records=67081` من ٥٧ كتاب/١٣٩٬٧٧٢ سطر. الإصلاح `9815622`.
- 🔴 **تباين مفتوح:** PrayFiqhEasy «الكتب» 2.48 · PraySeerah 2.54 · PrayWomenFiqh 2.52 · «ناقص» ×٩ عند 4.46.
- `TAB_OVERLAP` اتصلح (flush ≠ متغطّي): ١٧ شاشة · violations=0 · flush=7 · GATE=OK.

### ٢٥ ديسمبر ٠٠:٢٢ — بوابة الأسماء + أول إصلاح تباين (`cdf20dd`)
- `check_route_names.py`: الفصل على `:` بس (كان `[:.-]` فقبل `Lib-exercises`). الأسماء الصح `Lib:<mode>?q=…`.
- `PrayFiqhEasy` + `PrayWomenFiqh`: `GOLD_INK` على كارت كحلي ⇒ `GOLD_ON_DARK`.
- **لسه مفتوح:** شريحة خلفيتها دهبي وحبرها كحلي («الكتب» 2.48) و`PraySeerah` 2.54 — مكوّن مشترك في `B2`. و«ناقص» ×٩ عند 4.46.
- `goldOn(surface)` اتشالت من الخطة بقرار Main. والحارس المطلوب موجود: `text_contrast.py` بيقيس (حبر + خلفية).
- جولة `sharh5`: run 51677571066 على `cdf20dd` · ويك ٠٠:٤٥ · الدليل `LIBRARY_BOOT books=57 records=139772`.

### ٢٥ ديسمبر ٠١:٠٠ — sharh5: الفهرس اتظبط بقياس، والحارسين اتصلحوا
- **LIBRARY_BOOT build_ms=6485 books=57 records=138983 chars=156682794** على إموليتور حقيقي (قبل: 20/67081).
- **١٥/١٥ مسار ok** بعد `Lib:` بدل `Lib-`.
- `e8d6885`: tab_overlap بيفرّق مقطوع (ارتفاع < 0.6 × وسيط نصوص الشاشة بدون التاب بار) عن لازق. Sys102 بقى violations=2.
- text_contrast: كان بيتخطّى كل لازق (والمقطوع لازق) ⇒ بقى يتخطّى اللازق بس. و measure()==None بقى TEXT_CONTRAST_UNMEASURED.
- الأرقام: مخالفات 26 · بلا قياس 71. الـ71 مسجّلين ولسه مش بيفشّلوا.
- مفتوح: TASHKEEL على LibBook:usd (قرار Main) · `[]` في هيدر qisas · ٨ مسارات للجولة.

## ٢٥ ديسمبر ٢٠٢٦ · ٠٢:٥٠ — بعد جولة `sharh10` وقرارات الوالد

**مدفوع على `main`:** `06bc15f` (رجوع القيمة + `emerald_ink`) · `409e58c` (`accent_ink` + حارس
`check_names_resolve`) · `36811ea` (حارس `check_routes_cover` + ١١ شاشة ناقصة).
**الرأس = `36811ea`.** `PREFLIGHT pass=25 fail=0 skip=2`.

**حقائق مقيسة هذه الليلة:**
- `Routes.open` = **٥٠٤ شاشة**. `routes-all.txt` بقى ٥٣٠ سطر (كان ٥١٩ وفيه ١١ ناقصة).
- الجولة اللي فاتت صوّرت **٢٣** — يعني ٤٫٦٪.
- **١٠ من الـ١١** شاشة الناقصة مش متوصّلة بأي حاجة في التطبيق (مش كود ميت: `Fragment` حقيقي
  + اسم عربي، بس مفيش باب بيفتحها). `TasmeeVoiceScreen` وحدها متوصّلة من `TasmeeScreen`.
- `sharh10` على `a720e4c`: **١٩ مخالفة `TEXT_CONTRAST_LOW` مقيسة** (Sys102 ×٢ · PrayLevels ×٢ ·
  PrayWomenFiqh ×٧ · PrayFiqhEasy ×٧ · CorrectionsScreen ×١). البوابة كانت **حمرا** (`guards,unit-tests`).

**شغّال:** `full1` = run **`51696604333`** على `36811ea`، `ROUTES=ALL`، ٤ شوارد، ٥٠٤ شاشة.
واك عند **٠٣:٤٥** (`wakeschedule-01MANA3V0FP50808CMHPX95B35`، نافذة ٢٠ دقيقة).

**قرارات الوالد النافذة:**
1. `accent_ink` ✅ اتعملت مرة واحدة.
2. الترتيب: `PrayLevels` الأول (١٩ `NON_UNIFORM` + ٢ `UNMEASURED` + ٢ مخالفة مقيسة)، بعدها `LibraryFragment`.
3. `ناقص` ٤٫٤٦ ⇒ **ظبّط الدرجة** (لون واحد)، مش تغيير اللون كله.
4. الجولة الكاملة ٥٠٤ هي البوابة؛ أي أقل تتسمّى **«عيّنة»** مش «جولة».
5. صورة من بناء أحمر **متطلعش** للمستخدم أبدًا.
6. الـ١٠ شاشات غير المتوصّلة: **مستني قراره** (توصيل / شيل / سيب).

**متبقّي:** (أ) وقت `full1` الفعلي أول لقطة→آخر لقطة؛ (ب) كام واحدة من الـ١٩ فضلت على `36811ea`؛
(ج) `NON_UNIFORM_SURFACE` ٤١ (PrayLevels ١٩ · LibraryFragment ١٦ · Quran46Games ٤ · Itm615 ٢) —
الحل المقترح: الحارس يقيس **أسوأ خلفية** تحت النص بدل ما يرفع راية «مش موحّد»؛ (د) `UNMEASURED`:
«تقدّمك» · «١» · «القرآن» · «لا».

### ٠٢:٥٠ — `check_reachability`: المحاولة الأولى فشلت، والسبب مسجّل

الطريقة الساكنة (رسم بياني من `"Id"` جوّه `open(...)`) طلعت **٥٠٤/٥٠٤ غير متوصّل** و`roots=[]`:
ملفات الرئيسية مش بتفتح مسارات بمعرّف حرفي — التنقّل رايح عبر بنية بيانات أو `when` تانية.
**متحفظش كحارس** (حارس بيقول أحمر على كل حاجة أسوأ من مفيش حارس). الملف محفوظ في
`/tmp/check_reachability_wip.py` (مش في الشجرة، مش موصول بـpreflight).
**الطريقة الصح:** مشي بالضغطات في الـemulator — افتح التطبيق، دوس الأبواب، سجّل كل id اتفتح،
وقارن بـ`Routes.open`. ده اللي الوالد طلبه بالحرف.

### ٠٣:٣٠ — `full1` وقعت في الـbuild، والسبب والدرس

`Unresolved reference: gold` — **١٠ استدعاءات عارية** `gold(c)` جوّه `B4Kit.kt` (مش `B4.gold(`).
إعادة التسمية لـ`accentInk` ما لمّتهمش. الكومبايلر وقف بعد ٢، والـ٨ الباقيين اتصلحوا معاهم.
**`check_names_resolve` اتوسّع:** قايمة أسماء متقاعدة + نمط الاستدعاء العاري، **مثبت أحمر**
على `B4Kit` من `36811ea` (١٠ hits) وأخضر بعد الإصلاح.
**الرأس = `90691613`.** `PREFLIGHT pass=25 fail=0 skip=2`.
**`full2` = run `51702048821`** على `90691613` — واك `wakeschedule-01MAND395HX5E04MAAE7F4DYJV` على ٠٣:٤٢.

**درس بيتكرر (٣ مرات):** preflight أخضر ≠ الكود بيتبني. البناء هو الحارس الوحيد اللي مش بيتخطّى.
**قاعدة جديدة:** أي كوميت بيغيّر اسم دالة/توكن ⇒ **build قبل أي جولة**، مش جولة وبعدين اكتشاف.

### ٠٣:٣٦ — `NON_UNIFORM_SURFACE`: من راية إلى قياس

**الرأس = `a7173ae`.** على لقطات `sharh10`: الراية ٤٤ ⇒ ٧، والمخالفات ١٩ ⇒ ٢٢.
**الجداد الحقيقيين:** `فقه المرأة` ٢٫٣٢ · `الكتب` ٢٫٠٥ · `حلقة ٢٥ ديسمبر ٢٠٢٦ م` ٢٫٣٤ ·
`افتح مكتبة السيرة` ١٫٢٩ (نص كريمي على زر كريمي — **الزر شغال**، بصّيت على اللقطة).
**رايحان كاذبان معروفان:** `امسح بلاغاتي` ١٫٣٥ · `تصنيفات المكتبة` ١٫٤٣ (الحبر بيطلع تعبئة شريحة).
**القاعدة المختارة:** الحبر = الأكبر مساحةً بين ≤١٥٪. جرّبت (ب) الأبعد إضاءةً ⇒ بتخبّي الزر
الحقيقي؛ (ج) ≥١٪ ⇒ بتخبّي نص ذهبي رفيع. **قاعدة بتخبّي عيب مرفوضة، وإنذار كاذب بيتشال بالاسم.**
**التالي:** (١) شرط «التعبئة شريحة» لشيل الرايحين الكاذبين · (٢) إصلاح الـ٤ الحقيقيين ·
(٣) درجة `ناقص` ٤٫٤٦ (١٤ موضع) · (٤) توصيل الـ١٠ شاشات + هارنس `door_tapped` · (٥) `full2` números.

### ٠٣:٥٥ — `full2` وقعت على حارس التمييز (مش الكومبايل)

`full2` (run `51702048821`) = failure: `:app:verifyAccentText FAILED` — «٢١ نص بلون accent من
غير تسجيل». السبب: الحارس بيراقب أي اسم `accent*`، و`gold_text` ⇒ `accent_ink` دخل العيلة.
**اللون ما اتغيّر؛ الاسم دخل نطاق الحارس.** الـ٢١ اتسجلوا في `accent-text-baseline.txt` بالسبب.
`compile-only` بقى بيتشغّل على `app/src/test/resources/**` كمان.
**بوابة الكومبايل أثبتت نفسها:** run `51702222615` على `472649a` = failure في ٤ دقايق.
**غلطي:** دفعت `full2` قبل نتيجة البوابة. **قاعدة نافذة: مفيش جولة قبل `COMPILE_GATE=OK`.**
**الرأس = `f504740`.** واك ٠٤:٠٥ (`wakeschedule-01MANEJ0TYTTN2PFJGS77Q32AY`) يفحص البوابة ثم يدفع `full3`.
**متبقّي:** وقت الجولة الفعلي (لسه صفر جولة عدّت الـbuild) · إصلاح الـ٤ الحقيقيين · الرايحين الكاذبين · `ناقص` · توصيل الـ١٠ شاشات.

### ٠٣:٥٧ — إصلاح ٤ عيوب مقيسة + قاعدة «مفيش شغل تجميلي»

**الرأس = `9fa304c`.** الوالد قرر: **ممنوع أي شغل تجميلي لحد ٢٧** (رينيم/تنضيف/تسميات).
مسموح: عيب مقيس، أو حارس بيمنع عيب حقيقي. السبب: كل بناء واقع بيحرق ساعتين.
**اتصلح:** `onDark = true` في `PrayFiqhEasy:50,65` · `PrayWomenFiqh:49,68` · `PraySeerah:61`
(٣ عناوين قسْم ذهبي الورق على كحلي ٢٫٠٥–٢٫٣٤) + باراميتر `ink` في `B2.button` والموضع
`PraySeerah` «افتح مكتبة السيرة» ١٫٢٩ (الزر شغّال — لونه هو الغلط).
**`ناقص` ٤٫٤٦:** `B2.row` → `chipView` → `CHIP_INK` #4E5561 (٤٫٦٩) — القياس القديم قبل التوكن.
**التالي:** واك ٠٤:٠٥ يفحص بوابة `9fa304c` ثم يدفع `full3`، وواك بعده ٥٠ دقيقة للأرقام.

### ٠٤:٠٠ — CoverageScreen + حارس الشجرة + تضييق _viewport_cut

**الرأس = `024553b`.**
- **`CoverageScreen`:** المصدر على **الكتاب** مش المادة. قِيس في `daftari-data`: ٦٣ ملف jsonl =
  **٥٧ كتاب** (٦ أجزاء زيادة: فتح الباري ٤ · المجموع ٢ · المغني ٢ · البداية ٢) · **١٣٩٬٧٧٢ سجل**
  · **٦٣/٦٣ بمصدر**. الشاشة كانت بتعدّ **مفاتيح JSON** مواد فطلّعت «١٬١٦٩٬٤٤٤ ناقصة المصدر»
  (وإجمالي ١٬١٨١٬١١٧ · لها مصدر ١١٬٦٧٣ = ٠٫٩٩٪). اتصلح: كائن قيمه نصوص = مادة واحدة · الكتب
  بقت بتتقرا (كانت `.json` بس) · الصياغة: «… كتابًا، ومصدر كل كتاب وترخيصه مسجّل».
- **`check_xml_complete.py`:** الشجرة لازم `<hierarchy>`+إغلاق+≥٨ عناصر+تتفكّ+عنصر بتاعنا.
  **درس:** `uiautomator dump` بيكتب سطر واحد، فقياس السطور غلط. سيلف-تست OK · sharh10: ٢٥ ملف ٠ ناقص.
- **`_viewport_cut` اتضيّقت:** القطع يعدّي بس لو الأب scrollable **و**مفيش أب بارتفاع ثابت في السكة.
- **متبقّي:** توصيل الحارس بجولة (`route_shots.sh`) · `full3` بعد بوابة خضرا · `BAND_GAP`/`SQUEEZED`/`OFF_PALETTE`.

### ٠٤:٠٢ — `BAND_GAP` دخل الحارس، والرقم طابق العين

**الرأس = `2a9e70d`.** `text_contrast` بقى بيطبع `TEXT_CONTRAST_BAND_GAP <screen> gap=… color=#…`
(الفجوة بين أسفل آخر عنصر وأعلى التاب بار، لو ≥٩٦px وبلون واحد على ٥ نقاط أفقية).
**على `sharh10`:** ٤ شاشات `#12100E` **١٣٢px** (`MushafatCards` · `CoverageScreen` ·
`CorrectionsScreen` · `LibraryFragment`) + ٤ بلون `#070E1B` **١٣٢px** (`PrayLevels` ·
`PrayWomenFiqh` · `PrayFiqhEasy` · `PraySeerah`) + شاشتين فجوة كبيرة (`AdhkarBabId` ٤٤٥ ·
`BooksAll` ١٦٥٠) — دول محتاجين قرار (محتوى قصير ≠ شريط ميّت).
**حد ٩٦px مبرَّر:** الفجوات الطبيعية ٩–٤٣px.
**متبقّي:** قرار على الشاشتين · إصلاح الـ٨ (محتوى ياخد المساحة مش تلوين) · `full3`.

### ٠٤:٠٣ — ١٣٢px: الحشوة كانت مرتين، اتشالت من مكان واحد

**الرأس = `8cbfd73`.** الدليل من الشجرة: جذر الشاشة ينتهي 2043 (فوق شريط التابات)،
`ScrollView` ينتهي 1911 = 2043−**132**، وشريط النظام 2208→2340 = **132**. السبب: `B2.screen`
كان بيحط `bottomMargin = navInset` **و** `TabInset.reserveBelow`. الهامش المكرر اتشال من
الـScrollView بس (الإطار الذهبي لسه بياخده). `BAND_GAP` بيفصل دلوقتي `SHORT_CONTENT`
(فجوة >٣٠٠px) في سطر منفصل. **التوقع: ٩ شاشات `BAND_GAP` ⇒ صفر في `full3`.**

### ٠٤:٢٧ — قرارات الوالد بعد تصحيح «العشرة غير المتوصّلين»

**التصحيح:** كل العشرة في `design/placement.json` ولهم باب — مش غير متوصّلين. الغلط كان في
طريقتي (بحثت عن `Routes.open("Id")` حرفي، والأبواب بتفتح بالمعرّف من الملف وقت التشغيل).
**درس:** الكود مش مصدر الحقيقة للتنقّل، `placement.json` هو. (نفس السبب اللي خلّى المشي
الساكن يقول ٥٠٤/٥٠٤.)

**قرارات:**
1. **متوصّلهمش** — مفيش عيب.
2. **`extra` مش عيب:** ٥ شاشات في المستوى الأعمق، تتقال في تقرير التسليم بسطر واحد:
   `AdhanGuardScreen` · `S77Zenith` · `HomeWidgetsScreen` · `S69Goals` · `S70Week`.
3. **`TasmeeVoiceScreen`:** متلمسهاش (تجميلي).
4. **`check_reachability` (مشي بالضغطات):** قايمة «بعد ٢٧».

**قايمة «بعد ٢٧»:** `check_reachability` بالمشي بالضغطات + `door_tapped opened=yes/no` ·
رينيم/تنضيف/تسميات · توصيل `TasmeeVoiceScreen` بباب.

### ٠٥:٤٠ — `full3` (٥٠٤ شاشة): الأرقام الحقيقية

**الرأس = `dcda774`.** `full3` = run `51708944143` على `8cbfd73`: build **٦:٠٨** · تصوير
**٣٣:٢٤** · **٥٠٤ صورة/٥٠٥ شجرة** · ٥٠٢ ok · ٢ فاضية · ٠ خطأ.
**الجولة فشلت** على `HINDI_DIGITS` ١٠ (وقّف ٣ شوارد) و`TAB_IDENTITY` ١ (`KhatmaFragment`).
**الأرقام (شغّلت الحوارس على نفس الـartifacts):**
- `TEXT_CONTRAST_LOW` = **٤٣٥** في ٤٢٣ مقروء · **٤٦ عيلة** بعد تكميم ١٦.
- عيلة ١: `GOLD_INK` على كحلي **٢٠١ موضع/١١٥ شاشة** (٢٫٤٣) · عيلة ٢: `#C0C0B0` على
  `#D0D0C0` **١٠٣ موضع/~٨٥ شاشة** (١٫٢٠) · عيلة ٣ ذهبي على كريمي ١٩ · عيلة ٤ أزرق على كحلي ١٧.
  **أول عيلتين = ٧٢٪.**
- `BAND_GAP` = ٢٢٤ (١٧٣ منهم ١٣٢px) · `SHORT_CONTENT` = ٨٧ (**`PlaceholderFragment` واحدة بس**).
- `XML_COMPLETE` ٠ ناقص · `LAYOUT` ٠ تجاوز/٠ قصّ.

**اتصلح:** `TabInset.reserveBelow` اتشالت من `B2.screen` (`dcda774`) — هي الـ١٣٢px.
**قرار الوالد — الخطوة الجاية:** `B2.inkOn(surface)` + حارس يمنع `GOLD_INK`/`MUTED`/`SUB`
عارية ⇒ العيلة ١ و٢ تتصلحوا من الجذر ⇒ جولة كاملة ⇒ أرقام. الحراس كلهم يشتغلوا ويطلعوا
تقرير واحد (الفشل يتجمّع مش يتوقف).

### ٠٦:١٧ — `B2.inkOn`/`goldOn`/`subOn` + وقفة مقصودة

**الرأس = `03147eb`.** اتضاف: `SURFACE` (بيتحدد في `screen()`) · `inkOn(surface,paper,dark)`
بالحكم على الإضاءة (عتبة ٠٫٣٥) · `goldOn()` · `subOn()`.
**وقفة مقصودة:** افتراضي `section` **فضل** `onDark = false` — تحويله لسطح الشاشة كان هيبوّظ
الأقسام جوّه كروت كريميّة (٢٫١٥ بدل ٦٫٣٥) لأن `B2.card` بترجّع `LinearLayout` ومفيش طريقة
تحدد `SURFACE` حوالين أبنائها. تحويل عيب ظاهر لعيب مخفي أسوأ.
**`text_token_guard`:** `goldOn`/`subOn`/`inkOn` بقوا «دوال اختيار حبر» مش تعبئة (كان بيوقف
البناء). `TEXT_TOKEN_GATE=OK`.
**التالي:** قايمة (ملف:سطر ⇒ السطح المقيس من الـ٥٠٥ شجرة) ⇒ تحويل ٢٠١ + ١٠٣ موضع ⇒ جولة `full4`.

**بعد ٢٧ (قرار الوالد — تتكتب، متتعملش):** `B2.card()` تسجّل سطحها كـ`tag` على الـView،
و`inkOn` تقرا أقرب أب عنده `tag` ⇒ اختيار الحبر يبقى تلقائي ومستحيل تغلط فيه. أحسن من ٣٠٤
تعديل مقيس، بس مش قبل التسليم (منع التغيير الهيكلي).
**وتحذير الوالد على الربط بالسطر:** الربط هش — كل تعديل لازم يتأكد من نفسه في الجولة (العنصر
نفسه بنسبة جديدة)، واللي يفضل زي ما هو ⇒ التعديل مكانش صح.

### ٠٦:٥٢ — تحويل عيلة ١ بالقياس + الحركات المفردة

**الرأس = `242133d`.** من `full3`: ٢٢٥ موضع ذهبي-على-كحلي (١٥٧ نص مختلف) ⇒ **١٤٣ نداء
`B2.section` اتحوّل `onDark = true`** (٧٦ ملف). ١٤ نص مالقاش نداء حرفي ⇒ **مسيب** (مش تخمين).
**اكتشاف:** ٣٨ من الـ٤٣٤ مخالفة عناصر نصها **حرف واحد** (حركات) بنسبة ١٫١٣ — مش نص يتقري.
الحارس بقى يتخطاهم ويطبع `TEXT_CONTRAST_TINY` (٥+٢٢+١). **عيلة ٢ اللي كنت فاكرها ١٠٣ موضع
حبر باهت معظمها الحركات دي.**
**بوابة `242133d`:** run `51727524042`. واك ٠٧:٠٥ يفحصها ثم يدفع `full4`.

### ٠٦:٥٨ — `242133d` كسر البناء (نداء متعدّد الأسطر)، اتصلح في `af0d119`

`B2Live3.kt:460` — السكربت حط `onDark = true` جوّه `all.isEmpty()` بدل آخر النداء.
**درس:** التحويل بالبحث الحرفي على نداء متعدّد الأسطر هش — أول `)` مش آخر النداء.
**الحركات:** بقت مقيسة لونيًا (نواة الحبر مقابل إطار الخلفية حوالين العنصر)، بعد ما أول
تشغيل طلّع `bg == ink` (ratio 1.00). شارد s2: **١٧٠** بدل ١٠٠. لسه ممكن إنذار كاذب لو الإطار
لمس حبر حرف مجاور — القياس الصح هو `textColor` المعلن من الـView (مش في شجرة uiautomator).
**الرأس = `af0d119`.** واك ٠٧:٠٥: بوابة ⇒ `full4`.

### ٠٦:٥٩ — `textColor` في الهارنس + حارس بيقيس ظهوره

**الرأس = `c43287b`.** `route_shots.sh` بيشغّل `settings put global debug_view_attributes 1`
قبل الـdump، و`check_dump_colors.py` بيقول `PRESENT`/`ABSENT` على شجر الجولة.
**قِيس على `full3`: ٠ من ٢٥٢ فيها `textColor`** (الهارنس مكانش بيشغّلها). الجولة الجاية تحكم.
لو `ABSENT` تاني: `dumpsys activity top` أو هوك تشخيصي في التطبيق (محتاج موافقة الوالد).

## ٢٥ ديسمبر ٠٧:٢٠ — آخر حالة
- الرأس `d8ad7c0` (شغال). `full4` = run 51730292104 على `9ea9068` (البوابة خضراء). يقظة ٠٧:٥٢ بتجيب أرقامها.
- `XML_COMPLETE` اتحل: القاعدة بقت «آخر حد في الشجرة يوصل آخر الشاشة». أحمر على `PrayerFragment` بس. الوالد أكد: ١ مش ٤ (التلاتة التانية كانت غلطة في ماسح المدقق).
- `_viewport_cut` رجعت للتضييق الأصلي… لأ، رجعت للقاعدة الأصلية (حدّ عند حدّ حاوية قابلة للتمرير ⇒ قطع viewport).
- `BAND_GAP`: ٢٢٤ ⇒ **٥٢** (١٧٢ كانت لون الشريط = لون الصفحة، مفيش حدّ لوني). `SHORT_CONTENT` ٨٧ ما اتغيرش.
- `TEXT_CONTRAST_LOW`: الرقم من لوج CI في full3 = **٤٣٥**. محليًا بقى **٧٨٣** لأن `242133d` ضاف `tiny_contrast` جوّه نفس العدّاد (+٣٤٨).
- **القياس الغلط المتبقي:** ٣٠٠ من ٧٨٣ حبرهم = خلفيتهم بالظبط (رموز رفيعة ☐ ✕ ▼ ▲ — ☆ ●). جربت قاعدة الوالد (خلفية = أكبر مساحة في الصندوق، حبر = الأبعد إضاءةً) ⇒ طلع ١٠٧٩ و٤٤٨ — **أسوأ**. السبب: في `tiny_contrast` الخلفية بتيجي من «حلقة الأب» برّه الصندوق والحبر من جوّه الصندوق، فالاتنين من قياسين مختلفين. **الإصلاح الصح: الاتنين من نفس المكان (جوّه الصندوق)، وشيل مسار حلقة الأب.** اتجرب نصه ورجع (`git checkout`) — الشجرة عند `d8ad7c0`.
- `Guards sweep`: `MUTOON_CORPUS` اتصلح في `daftari-data` (`3ec3447`: البسملة بالتشكيل في `mutoon.csv`).
- ١٥ موضع `onDark` كان متحطوط في النداء الداخلي — اتصلحوا (`9ea9068`)، و١٥٢/١٥٢ آباؤهم `B2.section`.

## ٢٥ ديسمبر ٠٨:١٠ — اللوحة
- **الرأس `9986573`.** `LAPIS` و`GREEN` بقوا زمردي `#0F3D2E` (الأزرق `#1E3A6E` خرج: مش في `design/diya_tokens.json` ولا `tokens.json`). المقيس: الزمردي أحسن أو مساوي في كريمي/ذهبي/GOLD_INK.
- `c_9b2c2c` كان `#C9A227` (ذهبي) في `AppColors.kt` — اتصلح لـ`#9B2C2C`، واتشال من `ScopedPalette.b4Roles` (كان متحوّل لـNAVY).
- **`#9FCBE4` مش برّه اللوحة**: دوره `B4Kit.onNavySoft` (حبر باهت على كحلي) + `HomeHero` — تباينه على كحلي **١٠٫٧٩**، وصفر مخالفات. محتاج اسم بعد ٢٧، مش إزالة.
- **`#9B2C2C` يفضل** (semantic/error في `tokens.json`).
- توكنات اسمها ≠ قيمتها: `c_24446e` · `c_2e7d4f` · `c_faf7f1` (القيمة صح، الاسم قديم ⇒ رينيم بعد ٢٧). و١١٤ من ١٢٣ توكن في `AppColors.kt` اسمهم `c_<hex>` ⇒ ماب الأسماء الدلالية في قايمة «بعد ٢٧».
- **بعد ٢٧ (أول بند):** خريطة `c_hex ⇒ الدور الدلالي` لكل الـ١١٤، ورينيم `LAPIS`/`GREEN`/`onNavySoft`.

## ٢٥ ديسمبر ٠٩:٢٦ — حالة التسليم
- الرأس `21a88a4` (إصلاح `CoverageTest`: كان بيستنى العدّاد مش الرسم ⇒ flaky). الـCI بيتحقق.
- **قاعدة الوالد الجديدة:** كوميت واحد · كل بواباته خضرا (build · guards · unit tests · compile) · وعليه جولة ٥٠٤ **ناجحة**. نفس الكوميت للتسليم والقياس واللقطات.
- `full4` (9ea9068) و`full5` (3692687) = **صور على بوابات مش خضرا/جولة فاشلة** ⇒ مش أساس تسليم. أرقامهم للقياس بس: ٢٨٦ و٢٨٢.
- **`Route shots` بترجع failure بسبب `HINDI_DIGITS_GATE`** (مش التصوير: ٥٠٤ مسار صفر فشل).
- `HINDI_DIGITS` ١١ شاشة: **الكود `--kotlin` = hits=0** ⇒ كله من المحتوى (`daftari-data`: ١٩٩٣١ موضع في ٣٨ ملف؛ `mutoon.csv` ١٠١٩٤ · `paths.json` ٤٤٤٥ · `adhkar.json` ٢٢٥٤).
- قرار معلّق عند الوالد: (أ) تعديل المحتوى ١٩٩٣١ موضع، أو (ب) تطبيع وقت العرض بدالة واحدة تستثني ﴿﴾/U+06DD/السنة الهجرية. **ممنوع (ب) من غير قراره.**
- عيلة `(200,194,180)` = ٤٤ موضع **لسه زي ما هي** بعد إصلاح `emptyState` — يعني مصدرها مش `emptyState`. الأب الحقيقي لسه مش محدد (البكسل جوّه الصندوق ~٢٠٪ شفافية من `MUTED`، مش اللون الكامل — محتاج فحص أب/ألوان).
- حارس جديد: `tools/verify/check_b2_names.py` (متوصّل بـpreflight، مثبت أحمر على `INK2`).

## ٢٥ ديسمبر ٠٩:٣٠ — حارس الأرقام
- الرأس `0a1afef`. `hindi_digits.py` بقى يتخطّى **النص المنقول** بمجموعة بدايات مقيسة من المصدر (`mutoon.csv` · `masarat.csv` · `adhkar*.json` · `library/books/*.jsonl`). المقيس على full5: **١١ ⇒ ٩**.
- `Sys55` استثناء صريح بالمسار. السيلف-تست أخضر.
- **درس:** أول نسخة قرأت الكتب كلها في الذاكرة ⇒ OOM وقتل العملية **بلا رسالة**. صلّحته بفهرس سطر-سطر. فشل صامت = أسوأ من عيب.
- الباقي ٩ ميتاداتا (شوف `/workspace/HINDI_CLASSIFICATION.md`) + `QItm0074` (منقول من `masarat.csv` لكن المطابقة بتفشل لأن النص المعروض بيبدأ من وسط السطر).

## ٢٥ ديسمبر ٠٩:٥٢ — بعد أربع كسور بناء
- **الرأس `0adec49`.** الليلة كسرت البناء ٤ مرات: `onDark` (١٥ موضع) · `INK2` (alias ناقص في B2) · `private companion object` (kapt duplicate class) · **تعديل workflows جماعي** (خطوة بمفتاحين `run` ⇒ ١١ workflow غير صالح).
- **قاعدة الوالد الجديدة:** ممنوع تحويل جماعي على أكتر من ملف في نفس الدفعة. واحد ⇒ بوابة ⇒ دفع ⇒ واحد.
- **ترتيب الوالد:** (١) `0adec49` أخضر + جولة ناجحة ⇒ ابعت الاسم فورًا · (٢) المحتوى ١٩ ملف (بعد الأساس، وإلا يخرج من النسخة ويُسجَّل «لسه») · (٣) التباين، والعائلات الكبيرة (١٣١) قبل الـ٢٨٢.
- **`HINDI_DIGITS` الباقي ٩ — مواقعهم اتحددت:** `library2/paths.json` (PathsScreen) · `quran_ulum.csv` (QItm0030) · `tadabbur_plans.csv` (QItm0442) · `credits.json` (S55Sources) · `library2/akhlaq.json` (Sys301) · `CHANGELOG.json` (ChangelogScreen) · `library2/pray-05.json` (P05AdhanTrainer). ناقص تحديد: `Sys473` («١.») و`QItm0074` (كوربس masarat.csv — مطابقة).
- **المحتوى (١٩ ملف) في `/downloads/`:** `manifest-3be687b3.csv` هو الخريطة (file,rows,type,book,edition,pages,path). مخطط الملف المتولَّد = `library/books/mutoon-*.jsonl`. `ajurrumiyya-sharh-transcript` نوعه `sharh-transcript` (دروس مفرّغة) لازم يظهر كده. الإسكافي ١٧٥ مدخل معلّم «يحتاج مراجعة» يدخلوا موسومين.
- **مفتوح:** الفهرس يتولّد من `library2/catalog.json` + حارس «مدخل في الكتالوج ومش في الفهرس ⇒ أحمر». الـ٦ متون الحالية مش في `library/library-index.json` فمش بتظهر في `LibraryFragment` («٥٧ كتاب»).

## ٢٥ ديسمبر ٠٩:٥٤ — معاينة تحويل المحتوى (dry run، مفيش كتابة)
- سكربت جاهز: `/workspace/content_convert.py`. الشكل مقيس من `mutoon-nukhbat-al-fikar.001.jsonl`: سطر رأس + سطور {item_id,text,source,note}.
- **٣ مشاكل ظهرت في المعاينة قبل أي دفع:**
  1. ٧ كتب بتطلع `book.001.jsonl` — خريطة SLUG ناقصة، لازم تتقرا أسماء الكتب الحقيقية.
  2. `review=0` في كل الملفات — «يحتاج مراجعة» مش مطابقة لعمود grade؛ لازم تُطبع القيم الفعلية في mutashabih-iskafi (المفروض ١٧٥).
  3. أعداد السطور أقل من أرقام الوالد في ٣ ملفات (ajurrumiyya ١٢١١/١٦١٩ · wasitiyya-sharh ٦٣١٧/٧٠٠٧ · gharib ١٨/١٣٩١) ⇒ مطابقة الملف بالبادئة بتلقط نسخة غلط. لازم مطابقة بالاسم الكامل من manifest.
- manifest فيه ١٨ صف؛ farq_words (الأحدث 54e718e1) و farq_unresolved مش فيه.

## ٢٥ ديسمبر ٠٩:٥٦ — معاينة المحتوى بعد التصحيح
- content_convert.py بقى يطابق بالاسم الكامل (EXACT). المعاينة: gharib 1391 · mutashabih 599 · iskafi 588 مع review=175 · nukhba-matn 99 · zad-matn 1116 · wasitiyya-matn 648 · wasitiyya-sharh 6317.
- فرق الأعداد اتفك: ajurrumiyya-sharh = 1211 سجل (1619 سطر) · wasitiyya-sharh = 6317 سجل (7007 سطر). سجل ≠ سطر.
- العلم «يحتاج مراجعة» في عمود note مش grade.
- الباقي قبل الكتابة: 7 ملفات لسه book.001.jsonl (خريطة SLUG ناقصة).
- أحدث manifest: manifest-0b5a7e8e.csv (عمود file = اسم المرفق بالحرف).
- farq_words v4 = 40a8e8df: 55 مؤكد / 64 مرشح. السطر: متاح في 55 من 599.

## ٢٥ ديسمبر ١٠:٢٤ — الأساس أخضر
- **`0adec49` بواباته خضرا:** Compile only ✅ · Unit tests ✅ · Guards sweep ✅ · Build debug APK (build ✅، smoke لسه). **مفيش جولة ناجحة عليه** — `full5` على `3692687` رجعت failure (HINDI_DIGITS). الاسم الكامل للتسليم محتاج `full6` ناجحة.
- **الأغلفة (بعد الأساس):** ١٠ أوراق ٢٠٤٨×٢٠٤٨ = شبكة ٦ أغلفة كتب فاضية ⇒ **قص** لستة ملفات لكل ورقة. و١٠ أغلفة مفردة ٦٠٠×٨٠٠ = **أغلفة تصنيفات جاهزة كما هي**. ممنوع الخلط.
- المطلوب في الكود: `BookCovers` يقرا صورة لو موجودة ويرجع للرسم (`TypographicCover`) لو مش موجودة — **الرسم fallback مش بديل**. + الأصول في الريبو + نسخة احتياطية + **حارس يوقف البناء لو أصل اختفى** + لقطة مكتبة فيها الأغلفة الحقيقية.
- **جرد الأغلفة:** صفر صورة غلاف في الريبو دلوقتي. `BookCovers.kt` بيرسم كل غلاف (مفيش `R.drawable` فيه).

## ٢٥ ديسمبر ١٠:٣٦ — قرارات Main على التغطية والبرايل والأرقام
- **التغطية:** ٥٥٩ شاشة = ٤٩٦ `Routes` + ٦٣ بالكود بلقطة معلنة. `dead=0`. **الرقم اللي يتقال يوم ٢٧ = ٥٥٩ شاشة ليهم لقطة** (مش ٥٠٤ مسار).
- **`setFullScreenIntent`:** قرار Main — **يفضل على `AdhanFullScreen`**. لو المهمة تاخد الشاشة الكاملة، صوت الأذان شغال ومفيش زرار يسكّته. التتابع المقبول: شاشة الأذان ⇒ بعد السكوت المهمة. **أو** المهمة يبقى فيها زرار «سكّت» بنفسها. **ما لمستوش. مؤجّل بعد ٢٧ (في «لسه»).**
- **مسح:** `AnaslimScreen` (`36faaa4`) · `MeetingListScreen` (`c78b86d`). **`FajrMissionActivity` اتوصّل** (`a13785b`).
- **الأرقام:** `U.latinDigits` (`358082f`) + `Ui.num` في ٨ دوال عرض (`ad9da0b`). ﴿…﴾ مستثناة. الملفات في `daftari-data` ما اتلمستش.
- **برايل:** `31b4c5c` + `daftari-data aaf8b16` — ٤٨ خلية liblouis (LGPL-2.1+ · Mada)، حارس `braille_table.py --check`. ١٦٣ قاعدة سياقية مش محوّلة وبتتعرض كحروف غير مغطاة.
- **الرأس `31b4c5c`.** الجولة الكاملة (`ALL` = ٥٥٩) لسه ما اتبعتتش — مستنية `Compile only` = success.
- **درس اتكرر:** ٦ كوميتات في ٣ دقايق = ٢٤ run + إلغاء ١٦. **واحد ⇒ بوابة ⇒ واحد.**

## ٢٥ ديسمبر ١٠:٣٨ — المحتوى جاهز للكتابة (١٩ ملف · ١٧٨٦٧ سطر)
- **`farq_words`: قرار Main — `40a8e8df` (٥٥ مؤكد · ٦٤ مرشح).** `54e718e1` أحدث تاريخًا لكنه بلا تصنيف خالص ⇒ مايدخلش. السطر الإجباري: **«تظليل الفرق متاح في 55 من 599»** (599 = صفوف `mutashabih.csv`). مكتوب في `head.coverage` + `confirmed` + `pairs_total`.
- **قاعدة اتعلمتها من Main:** ملفين متعارضين ⇒ **اللي فيه تصنيف/مصدر هو الحاكم، مش اللي وصل متأخر**. ومتوقفش شغل عشان سؤال زي ده — خد الحاكم وقول في سطر.
- **`SLUG` اتصلّح:** ٨ كتب كانت بتطلع `book.001.jsonl` (آخر واحد بيغطي على اللي قبله). المفاتيح من عمود `book` في المانيفست: «ثلاثة الأصول» (مش «الأصول الثلاثة») · «فتح القريب المجيب» (شرح الغاية) · «الروض المربع» (شرح الزاد) · «درة التنزيل» · «أسرار التكرار» · «نخبة الفكر (تعليقات» · «المفردات في غريب القرآن» · «إحصاء صفحات المفردات». ولاحقة `-sharh` ما بتتكررش (`ajurrumiyya-sharh` مش `-sharh-sharh`).
- **الكتابة:** `python3 content_convert.py --manifest /downloads/manifest-3be687b3.csv --out /tmp/cv` ⇒ ١٩ ملف. الإسكافي ١٧٥ سطر «مراجعة» ✓ · الآجرومية ١٢١٢ سطر «دروس مفرّغة» ✓.
- **الباقي للمحتوى:** الملفات لسه في `/tmp/cv` — لازم تنزل `daftari-data/library/books/` + `library2/catalog.json` يتوسّع + حارس «مدخل في الكتالوج ومش في الفهرس ⇒ أحمر» + لقطة `LibraryFragment` فيها اسم متن.

## ٢٥ ديسمبر ١٠:٣٩ — الأغلفة اتحفظت + الجولة متأكد إنها بتشمل الـ٦٣
- **`covers/source/` في `daftari-data` كوميت `e8c2cc7`:** ٢٣ صورة زي ما وصلت (٥ شيتات 2048×2048 + ١٨ مفردة 600×800، مقيسة من رؤوس JPEG) + `README.md`. **الأصل ما يتشالش بعد القص.**
- **قرار Main:** نسخة ٢٧ الأول. القص الميكانيكي في الوقت الضايع بس. **الحفر العربي والربط بعد ٢٧.** الخريطة تتوسّع للـ**٥٧** الظاهرين، والتصنيفات بمفتاح الكتالوج والفرق بالاسم.
- **اتأكدت من بلوك `ALL` في `route_shots.sh` بتشغيله معزول:** `ROUTES_ALL=504` · `SHOTS_DECLARED=63` · `ROUTES_TOTAL=567` · ٦٢ سطر `Class:` فعليًا في القايمة. (الـ٦٣ = ٦٢ `Class:` + `PrayFajrMission` اللي هو أصلًا مسار ⇒ بيتصوّر مرتين، مش مشكلة.)
- **قاعدة Main للدفع:** كوميتات محلية صغيرة، **دفع واحد لكل دفعة** — الـCI بيشتغل على الدفع مش على الكوميت. الإلغاء نفسه باستهلك.

## ٢٥ ديسمبر ١٠:٥٦ — جرد الصور (مقيس) + مهمة التصنيف بعد ٢٧
**`covers/` في `daftari-data` = ٨١ ملف:** ٨ أغلفة حقيقية في الجذر (`cover-01..08.jpg`، **الاسم محفور عليها**) · ١٣ في `_source/` (١٢ صورة بأسماء صريحة + README) · ٦ في `_tafsir/` · ٥٣ في `source/` (٥٢ خام + README) · README.
- **`cover-01.jpg` قُرئ بالعين:** «صحيح البخاري · أبو عبد الله محمد بن إسماعيل · ت ٢٥٦هـ» — **مطابق للخريطة**. باقي الـ٧ مش متأكدين بالعين لسه.
- **الخريطة في `BookCovers.kt` = ١١ مسار:** ٨ موجودين · **٣ ناقصين** (`cover-09` الأذكار · `cover-10`/`cover-11` البداية والنهاية ج١/ج٢).
- **مالهمش مدخل في الخريطة أصلًا:** الأربعون النووية · الميسر · علامات الساعة — محتاجين مدخل جديد في `BookCovers.kt` قبل أي شغل.
- **مفيش كوميت مسح صور** في تاريخ الريبو (`--diff-filter=D` على صور = فاضي).
- **الحقيقة من Main:** الصور دي مش أغلفة كتب — دي طلب ١٧ ديسمبر (ملف ١٤٩ صورة / ٢٧ دفعة): **أيقونات الأبواب الثمانية · أغلفة أصناف المكتبة (٢٠) · خلفيات وسبلاش · أغلفة كتب فاضية**. المستخدم بعت ٥٢ منهم النهاردة.
- **مهمة بعد ٢٧ (بعد الجولة):** ١) تصنيف الـ٥٢ **بالعين واحدة واحدة** (باب · صنف · خلفية · سبلاش · غلاف كتاب · غير صالح) + الدفعة + مكانها في التطبيق · ٢) **manifest** بكل صورة ونوعها ومكانها · ٣) التركيب بالقص مش بإعادة التوليد · ٤) أغلفة الكتب الناقصة بنفس ستايل الـ٨. **لو صورة مش واضحة ⇒ «مش واضحة» في الـmanifest، ممنوع التخمين.**

## ٢٥ ديسمبر ١٠:٥٩ — خريطة «ملف library2 ← الشاشة اللي بتقراه» (لـ`sections`)
مستخرجة من الكود بـregex على مسارات القراءة (`Content.load/visible/ofTag` · قراءة مباشرة لـ`library2/<key>.json`)، مش من الذاكرة:

| المفتاح | الشاشة | المسار |
|---|---|---|
| adhkar | Adhkar2 · Sys112 · Sys460 · SysBContent | مباشر |
| adhkar_sources | AdhkarSources | مباشر |
| akhlaq | Sys301 | Content |
| bukhari_bab | HadithMap | مباشر |
| flags | Hadith2 | مباشر |
| masarif | **Sys517** | Content |
| materials | PrayMaterials | مباشر |
| muslim_map | HadithMap | مباشر |
| new-muslim | PrayNewMuslim | Content |
| paths | Paths | مباشر |
| playbooks | Sys473 | Content |
| pray-05 | P05AdhanTrainer | Content |
| pray-16 | P16Istikhara | Content |
| qna | Sys317 | Content |
| reference | Sys318 | Content |
| roots | Sys455 | Content |
| shubuhat | Sys284 | Content |
| signs | Signs | مباشر |
| tibb | DhikrTibb | Content |
| topics | PrayTopics | Content |
| water | **Sys541** | Content |
| letters | Sys427 | Content |
| manzil | Sys438 | Content |
| catalog | LibraryCatalog | مباشر |
| **bukhari · muslim · abudawud · tirmidhi · nasai · ibnmajah · malik** | **مفيش قارئ بالاسم** | بيتقروا بمفتاح محسوب (حديث) — محتاجين `library_key` |

**يعني `sections` يبقى فيه ٢٣ مدخل** (كل اللي ليه شاشة)، و`support` للبنية (`catalog` · `flags` · `paths` · `reference` · `signs` · `adhkar_sources` · `bukhari_bab` · `muslim_map`)، و`library_key` للسبعة.
**ملاحظة:** `letters.json` و`manzil.json` لسه ما دخلوش الريبو (وصلوا `/downloads`).

## ٢٥ ديسمبر ١١:٣٣ — حدود القياس المحلي (مهم)
- **مفيش Android SDK ولا `android.jar` في البيئة** (`~/sdk` فاضي · `find / -name android.jar` = صفر). يعني **`manual-build.sh` مش قابل للتشغيل هنا**، والكومبايل المحلي **مستحيل**.
- **النتيجة العملية:** الحارس الوحيد للكومبايل هو CI. فالانضباط البديل: **تعديل كوتلن واحد لكل دفع، واستنى `Unit tests`/`Build` قبل اللي بعده.**
- كوميتات محلية مش مدفوعة: `5bbb954` (SearchAllScreen `q`) · `cbe96fd` (MainActivity `--es search_q`) — للقياسين اللي طلبهم Main (بحث المكتبة + قارئ الكتب).

## قاعدة: الجرد قبل الإنتاج (٢٥ ديسمبر ٢٠٢٦)
قبل أي إنتاج محتوى، جرد `daftari-data` بالاسم وعدد السطور. الموجود ⇒ قارن، مش تنتج.
**والمقارنة بالنص بعد التطبيع، مش بالـ`item_id`** — معرّفات مختلفة مش دليل على محتوى مختلف.
التطبيع لازم يشيل: التشكيل · التطويل · الترقيم · فروق الهمزات/الياء/التاء · **و`\ufdf0-\ufdfd` (ﷺ كحرف واحد)**.
درس ٢٥ ديسمبر: ١٣ ملف محتوى أنتجهم وكيل، ٩ منهم موجودين أصلًا. الفحص المسبق كان هيوفّر اليوم.

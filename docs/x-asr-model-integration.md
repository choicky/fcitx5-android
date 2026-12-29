# X-ASR manual model comparison (2026-10-02)

The original integration batch below is a historical boundary. Its model-order wording is
superseded by the current unified order documented in the implementation boundary.

## Change Contract

Goal: add the exact X-ASR offline INT8 and 960 ms streaming INT8 artifacts to the
existing Local model manager and manual service selection. Both X-ASR models are
production Local models for D035 and are eligible for the existing one-click
recommendation when installed, enabled and runtime-ready. Allowed scope: pinned
model metadata, file verification, necessary recognizer adapters, two labels,
focused tests and progress/license records. Preserve Provider/VoiceInputFlow,
existing model recommendation/fallback behavior, installation/download/pause/
resume/cancel/SHA/atomic replacement, Mic/Space/Stop/Cancel, current capture limit,
and all Toolbar/Dictionary behavior. Preserve every existing Voice Settings
section, order, title, component, style and interaction. Expected delta: two new
 manual Local choices; recommendation follows the existing user-visible model order.
 Historical D035 fallback order in the original batch was X-ASR offline → FunASR Nano →
 X-ASR 960 ms streaming; the current order is X-ASR offline → X-ASR 960 ms streaming → Nano.

## Current implementation boundary

Historical boundary: the first implementation was **import-only**
(`downloadBase=null`) because the existing installer accepted only per-file URLs.
The current implementation adds a fixed tar.bz2 archive source for each model.
The archive uses the existing ModelJobs/ModelTasks lifecycle, HTTP Range resume,
the same pause/cancel handle, whole-archive verification, safe temporary
extraction, and then the existing per-file SHA and atomic installer. Multiple-file
Import remains available. No new UI section, page, Provider or hotword path was added.
The single stable local-model order is X-ASR offline INT8 → X-ASR 960 ms streaming INT8 →
FunASR Nano. The same explicit order drives the model-management rows, Provider selector,
one-click recommendation traversal, and D035 candidate priority; recommendation and D035
still apply independent qualifications. Both new entries
have `recommendationEligible=true` by default and `production=true`. Existing model
qualifications,
defaults and download paths are unchanged.

The project includes sherpa-onnx 1.13.8 and the same LocalAsrEngines adapter in
both debug and release. The AAR's Kotlin API and JNI/native libraries are
available to both variants; model weights remain on-demand and are not bundled.
The archive adapter uses Apache Commons Compress 1.27.1 (Apache-2.0), recorded in
the MoQi third-party inventory; its transitive notices remain part of final SBOM
and release review.

## Exact artifacts and file verification

Registry snapshot: xifan2333/vinput-registry
`da1010e99e3e3b79fcbd41bf9c267e1e68f80881`, registry/models.json.
fcitx5-vinput implementation snapshot:
`cd59da9d82f0cb4c9a9f789ff044c956174a8b0d`.
Both GitHub archives were actually downloaded and size/SHA-256 checked on
2026-10-02. Do not replace these hashes with a newer same-name asset. The shared
asr-models tag and filename are mutable; identity is pinned by size/hash/asset ID.


### Offline INT8

Registry ID: `model.sherpa-onnx.x-asr-zipformer-transducer-zh-en-punct-int8`. Asset ID: `460927314`. Archive: 136396739 bytes;
SHA-256 `5d02c36d7b44e886b7c8f0d8e051f8713acab96c264bb6ef9e718be39a6a2224`.

[Fixed archive URL](https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-x-asr-zipformer-transducer-zh-en-punct-int8-2026-06-03.tar.bz2).

All entries are under `sherpa-onnx-x-asr-zipformer-transducer-zh-en-punct-int8-2026-06-03/`. Recognition files (catalog stores these actual extracted sizes/hashes):

| File | Bytes | SHA-256 |
|---|---:|---|
| encoder-epoch-99-avg-1.int8.onnx | 161015713 | 7f6aa62056efd8af9da13e0faa81cd3f284d2fb2e3b63de56fd2dfd3450910dc |
| joiner-epoch-99-avg-1.int8.onnx | 2581422 | aedb7fa697b2ab43f20499826fff7c997eea7d67db77be97769aeeeb726e63b3 |
| tokens.txt | 58806 | b818a60878b9aae978cbb8ad594acbd403d76d1af2e31ef4197c84e2dbdba27c |
| decoder-epoch-99-avg-1.onnx | 11309084 | 72f47405d3c1033bebccbef82f90071e7b4ba3e71b9c986f2b74244b25723aed |

### 960 ms streaming INT8

Registry ID: `model.sherpa-onnx.x-asr-960ms-streaming-zipformer-transducer-zh-en-punct-int8`. Asset ID: `460927089`. Archive: 133895831 bytes;
SHA-256 `0a92b798bd6801c333c7ce8aebf5ba769bfe7f3f3511699a67837b2288428603`.

[Fixed archive URL](https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-x-asr-960ms-streaming-zipformer-transducer-zh-en-punct-int8-2026-06-05.tar.bz2).

All entries are under `sherpa-onnx-x-asr-960ms-streaming-zipformer-transducer-zh-en-punct-int8-2026-06-05/`. Recognition files (catalog stores these actual extracted sizes/hashes):

| File | Bytes | SHA-256 |
|---|---:|---|
| decoder.onnx | 11309084 | a1cbc9eac2d5e3fb6617a218c67ad6daaa7f4e0fd225f08b2c22ab0413c8c257 |
| encoder.int8.onnx | 155276576 | 017e3cf23097302dbc57ebd72cf4a209cf55c367920669e2d9ce9c0381a96ddd |
| tokens.txt | 58806 | b818a60878b9aae978cbb8ad594acbd403d76d1af2e31ef4197c84e2dbdba27c |
| joiner.int8.onnx | 2581422 | aedb7fa697b2ab43f20499826fff7c997eea7d67db77be97769aeeeb726e63b3 |

Each archive also contains bpe.model, README.md, test_onnx.py and test_wavs/0–3.wav.
Neither archive contains LICENSE or NOTICE. bpe.model is a SentencePiece model
used by vinput's optional hotword vocabulary preparation; the actual packaged
test_onnx.py scripts both decode using tokens.txt without reading bpe.model.
The project's recognizer config also uses tokens.txt without hotwords and
**does not need bpe.model or generated bpe.vocab**. Only the four recognition files are installed.
No model weights, test audio or exporter script is committed or bundled in APK.
The previously researched offline HF mirror is **not the same binary**: its
encoder/decoder SHA-256 differ from this verified archive. It is not a substituted
download source. No matching fixed per-file streaming source was established.

## Licenses and download record

- Original model card: GilgameshWind/X-ASR-zh-en revision
  `689ff18c584d29910da37b6fe904db0c1489c9d1`, metadata and License section
  declare Apache-2.0; card links Gilgamesh-J/X-ASR.
- Original source: Gilgamesh-J/X-ASR
  `838297cd47fed858e6cf72eaf5a52f948a3edd73`, root LICENSE and README declare
  Apache-2.0. The original LICENSE is preserved in
  [licenses/X-ASR-Apache-2.0.txt](licenses/X-ASR-Apache-2.0.txt).
- Export source: sherpa-onnx
  `040afe360a38e25daaa325ce8889abf93ea02609`,
  scripts/zipformer-transducer/x-asr/{export-non-streaming,export-streaming}.sh
  and .github/workflows/export-x-asr.yaml. Root LICENSE is Apache-2.0;
  bundled test script attributes Copyright 2026 Xiaomi Corp., author Fangjun Kuang.
  Scripts use the author's punctuation-finetuned checkpoint and tokens through
  mutable main URLs, then icefall ONNX exporters. Icefall's current root LICENSE
  at `3f848bb6d0acc970c9b294a30ca0a04a7c9c78d1` was separately checked as Apache-2.0;
  the historical exporter revision is not pinned.
- Actual package README links the author; it supplies no License/Notice text.
  Missing package notices and precise historical export/checkpoint mapping remain
  distribution-audit gaps. Author declaration is evidence for private testing,
  **not a claim that every archive redistribution obligation is closed**.
- The app now exposes the fixed upstream archive URL through the existing
  download action. The archive and each extracted recognition file are pinned by
  size and SHA-256; `distributionApproved` remains false until the missing package
  notice and precise historical weight/export mapping are resolved. This records
  a concrete source without claiming that every redistribution obligation is closed.
  Archive sample audio/export test script licensing would need separate review if
  redistributed; neither is used by the app. No weights are hosted or mirrored by us.

[Author card](https://huggingface.co/GilgameshWind/X-ASR-zh-en/blob/689ff18c584d29910da37b6fe904db0c1489c9d1/README.md),
[Author license](https://github.com/Gilgamesh-J/X-ASR/blob/838297cd47fed858e6cf72eaf5a52f948a3edd73/LICENSE),
[Export workflow](https://github.com/k2-fsa/sherpa-onnx/blob/040afe360a38e25daaa325ce8889abf93ea02609/.github/workflows/export-x-asr.yaml).

## Recognition configuration and evidence

Offline: OfflineRecognizer + OfflineTransducerModelConfig, INT8 encoder/joiner,
FP32 decoder, tokens.txt, CPU, 16 kHz/80-dim defaults, modified_beam_search
(default maxActivePaths=4), modelType empty for metadata detection. Streaming:
OnlineRecognizer + OnlineTransducerModelConfig, modified_beam_search (default
four paths), same features, endpoint detection disabled (existing user Stop
behavior). No hotwords/BPE vocab or LLM/transcript postprocessing is configured.

Only X-ASR streaming adds 30,720 zero samples (1920 ms, two 960 ms chunks)
before inputFinished(), then decodes all ready frames for one final result.
Older streaming models still use zero extra padding. The earlier 960 ms
(one-chunk) padding was measured on four 4.7–10.1 s clips, where it matched
1920 ms; a 2026-10-25 recheck on a 16.2 s two-sentence clip showed the one-chunk
tail left the last partial chunk undecoded and dropped the final two characters.
Two chunks restore that tail. The padding is decoded faster than real time, so
it does not add two seconds of stop-to-final latency. New X-ASR partial logs
contain only count/length, never transcript content; partials still do not reach
preedit. Final logging remains existing aggregate metrics. Audio/transcripts are
not newly persisted.

## Punctuation evidence (2026-10-25)

Fixed corpus: the four Apache-2.0 `test_wavs` shipped in the pinned X-ASR
archives (Mandarin and Chinese-English code switching), two 1 s-silence
concatenations of those clips (14.5 s and 16.2 s), and 1 s of empty audio.
Baseline and candidate ran through the real sherpa-onnx 1.13.8 adapter
configuration (numThreads=2, 20 ms chunks), not a separate pipeline. Reference
for lexical comparison is the offline X-ASR final; there is no independent
human transcript, so the numbers are agreement with that reference, not CER
against ground truth.

| Final config | Mean CER vs offline | Terminal punctuation |
|---|---:|---:|
| Streaming greedy, 960 ms tail (baseline) | 0.0767 | 0/7 |
| Streaming beam-4, 960 ms tail | 0.0624 | 1/7 |
| Streaming beam-4, 1920 ms tail (current) | 0.0584 | 1/7 |

An intermediate greedy run (mean 0.0726) exists in the evidence as
`x-960-greedy-tail2000-corpus.json`, but its recorded tail length conflicts
between the result filename and an earlier summary and no per-run command log
exists; it is therefore not used as a data point here.

Offline X-ASR returned terminal punctuation on all six speech clips (the empty
clip stayed empty). The streaming export
rarely does (1/7): inspecting the final token sequence of a clip whose offline
result ends in `。` shows the stream ending on `三` with no punctuation token. The
missing mark is therefore model-export output, not loss in finalization or the
editor commit; the app does not strip punctuation. This is why no rule appends
a period or infers a question mark. Streaming remains the lower-punctuation
choice; the offline model is the punctuation-capable one. Device latency and
quality for the new decoder setting remain unverified. v0.1.3-fusion.14 was
published on 2026-10-25 from this exact locally built, release-signed artifact
(no rebuild, no CI); device acceptance is still pending and is not implied.

FunASR Nano on the same six speech clips returned nonempty, punctuated finals
and no truncation; all six installed files matched the catalog sizes and
SHA-256 values. The earlier device baseline used the same model revision and
adapter settings, so no model-identity or configuration regression was
reproduced host-side; the owner's quality concern remains unresolved pending
device experience. The accepted 30 s protective ceiling (D081) is unchanged;
clips longer than 30 s are still finalized at the ceiling by policy.

Both exact packages **loaded successfully** in sherpa-onnx 1.13.8 Linux aarch64
Python native runtime. Four 4.69–10.05s archive clips per model returned nonempty
finals; streaming outputs contain Chinese and Latin characters. A 21.60625s
in-memory mixed/pause clip returned nonempty output in both models; streaming
960/1920ms padding results matched. This is native-runtime interoperability,
not Android AAR/device verification or a CER/WER/quality PASS. Test harness wrote
only numeric/boolean results; no combined audio or transcript text was saved.

Focused JVM checks cover manual selection, persistence identity parsing,
recommendation exclusion, fallback exclusion, runtime/file/enable prerequisites,
existing actions, padding/final order, cancel-without-finalize, installation,
archive extraction/path rejection, archive hash preservation, archive pause/resume
Range behavior, pause/resume/cancel and preservation of old models. Optional XAsrImportInteropTest
(set X_ASR_FIXTURES to the extracted archive parent) imports the real pinned
files and rejects altered tokens while preserving the verified installation.
Existing exact catalog-list expectations were expanded for the requested new
entries; old model order and download assertions remain, with archive source and
hash assertions for X-ASR. No failing test expectation was weakened.

The original 2026-10-02 batch could not configure a local Gradle Android build
because no Android SDK was installed; its debug loader compilation against the
real pinned 1.13.8 AAR classes was a compile-risk check, not an APK build or
Android native loading claim. The current validation host has the SDK, so the
2026-10-25 batch runs the real `:app:testDebugUnitTest` and Release build (see
the release evidence below). CI and device state remain separate; never infer
device PASS from compilation or a local APK.

## Physical-device comparison checklist (pending)

1. On vivo/Redmi, install this branch's debug APK. Keep existing data and models.
   In the existing Local section download each fixed archive; verify progress,
   pause/resume/cancel, checksum/install, details/attribution, enable and Use/current-service display.
2. Verify an installed and enabled X-ASR is selected by One-click recommendation before
   System ASR, while D035 uses the same explicit X-ASR offline → X-ASR streaming → Nano order
   and skips disabled, incomplete, or runtime-unavailable models. Verify this in both debug
   and release. Historical records that excluded X-ASR from recommendation apply only before
   the recommendation-fix batch.
3. Use the same short Chinese and mixed-language phrases with a final pause;
   compare omissions, substitutions, punctuation and sentence ending. Record
   results voluntarily outside the app; do not enable full transcript logging.
4. Measure first recognizer partial latency through metrics (no new partial UI),
   stop-to-final latency, peak Android PSS/memory, repeated cold/warm sessions.
5. Mic click→click Stop; Space hold→release; slide-up→cancel; cancel while loading
   and finalizing; switch input field/hide keyboard. Cancel must commit nothing;
   late/duplicate callbacks must not submit text, normal final submits once.
6. Repeat start/stop 10 times, alternate both new and both existing models;
   inspect resource release/recovery and existing Mic/Space behavior.
7. Tampered or missing recognition files must not install; valid import and delete
   use existing actions. Existing downloads must retain progress/pause/resume/cancel.
   Confirm no section/style/button/layout changes beyond the two added rows.

[D081](https://github.com/choicky/fusion-controller/blob/main/docs/DECISIONS.md#d081--bounded-asr-capture-duration-policy)
keeps the common 180 s capture ceiling for both X-ASR models. Nano stays at 30 s.
The October batch's earlier 60 s cutoff and exclusion of segmentation and
longer recordings describe that batch only.

**Current change (2026-12-29, device check pending).** For offline INT8 only,
each full 35 s buffer selects the earliest minimum-energy 300 ms window with
centre at or after 20 s. Its last possible centre is 34.85 s. If input continues,
a single worker decodes through the chosen centre while capture retains the
remaining samples. Stopping at or below 35 s still gives one decode. The session
joins nonempty results with a space only between ASCII letters or digits and
returns one final. A failed segment rejects the entire result.

**Phone evidence.** The owner observed failure on long offline speech.
No exact duration, device model or log was recorded.

**Host evidence.** On x86_64 with sherpa-onnx 1.13.8 and the offline pin above,
40.08 s decoded and 40.10 s failed at
`/encoder/0/layers.0/self_attn_weights/Reshape_3`. The shapes suggest a fixed
3999-entry relative-position table (about 2000 frames of 20 ms). This explains
the margin below 40 s. Quiet cuts yielded complete text for 48.5, 97 and 167 s
where unsegmented decoding failed. Hard 10 s cuts split words.

## Release evidence (2026-10-02)

The three-model convergence is included in signed release `v0.1.3.7`,
source commit `b31ae5f71d34d863a1aa5fcad6490a0f03135eb9`. The GitHub Release
workflow passed its release build and package/signature checks ([run
37045975799](https://github.com/choicky/fcitx5-android/actions/runs/37045975799)).
The attached arm64-v8a APK is
`org.fcitx.fcitx5.android.moqi-v0.1.3.7-0-gb31ae5f7-arm64-v8a-release.apk`,
package `org.fcitx.fcitx5.android.moqi`, and SHA-256
`3b951a6dd1bb427fb558b5eef6043e6c94a2e3a68248b787370ec3d880571566`.
The APK contains the shared sherpa-onnx runtime and arm64 JNI libraries;
models remain user-downloaded through Voice Settings. This release did not
require new real-device acceptance. The owner-reported basic X-ASR use and
subjective comparison remain limited evidence; long-utterance, latency/memory,
offline, cancellation/repeat-submission, and detailed download/fallback checks
remain unverified on device.

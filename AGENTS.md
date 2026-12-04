# AGENTS.md — fcitx5-android

Repository-local execution rules for the `fcitx5-android` product repository. This
file applies to the repository and all subdirectories unless a future narrower
`AGENTS.md` overrides it.

`fusion-controller` is the canonical authority for cross-project requirements,
accepted decisions, roadmap, architecture, branch policy and the engineering rules
in its `AGENTS.md` (including its Documentation Reconciliation rule). This file
holds repository-local rules only; where a rule says "see controller", read that
authority rather than inferring it here.

## Workspace artifact lifecycle

Choose storage by artifact lifecycle, not historical habit:

- `~/worktmp/fcitx5-android/<task>/` is durable recovery storage for
  CHECKLIST/recovery state and important raw evidence, diffs, reports, results,
  or release evidence that must survive interruption. It is not a permanent
  evidence repository or a replacement for Git, PRs, or project documents.
- `/tmp/fcitx5-android/<task>/` is disposable/regenerable scratch for builds,
  extraction, inspection copies, intermediate files, and diagnostics.
- `/dev/shm/fcitx5-android/<task>/` is only explicit, small, short-lived,
  fully-disposable RAM-backed scratch; it is not the default workspace.
- Git, commits, PRs, and accepted project documents remain the durable
  authority and normal review handoff. Preserve the existing product, release,
  signing, build, CI, and repository rules.

Keep development lightweight for small, clearly non-behavioral changes. For a
meaningful implementation batch, use the following Change Contract flow:

Change Contract
→ implementation
→ actual diff review
→ negative-diff review
→ compile-risk pass where relevant
→ local validation where available
→ commit/push/PR
→ CI only when required by the Task Contract, release gate, repository rule,
  or explicit user request
→ behavioral ambiguity/change = STOP

## Actual diff review

See `fusion-controller/AGENTS.md` → 「实现与验证流程」 and 「Change Contract 与自主 CI
边界」: review the actual base, HEAD, changed-file list and complete relevant diff
before approving a batch; an implementation report is intent, not a substitute for
the actual code. In this repository the actual diff matters most for cross-file
changes, Android lifecycle or input-window changes, Voice/ASR,
persistence/configuration, Toolbar/editor behavior, drag/drop, and changes to
existing product behavior.

## Negative-diff review

See `fusion-controller/AGENTS.md` → 「实现与验证流程」 and 「Change Contract 与自主 CI
边界」: every meaningful batch must explicitly answer what else changed outside the
requested behavior, and an unauthorized behavioral delta is a STOP. UI or
configuration work must not silently change business logic, runtime eligibility,
persistence semantics, lifecycle, trigger behavior, provider/backend selection,
unrelated settings, or existing keyboard/input behavior.

## Compile-risk pass

When the authoritative Android compile/test toolchain is unavailable locally,
perform an explicit compile-risk review before push. For modified or newly
added Kotlin/Android code, inspect the complete changed expression and its
immediate type/API context, including as applicable:

- Android API and property/method names;
- Kotlin property mappings;
- imports, receiver scope, and extension/DSL availability;
- constructor arguments, overloads, and nullable/non-null types;
- object/Companion/class/instance distinctions;
- View, ViewGroup, and LayoutParams APIs;
- project-specific APIs and expected receiver types;
- API-level and version assumptions.

Do not inspect only the compiler-highlighted token during a compile repair.
This pass reduces avoidable CI round trips on tasks that do require CI, but does
not replace compilation.
Run the authoritative local checks whenever they are available.

## Local validation and APK delivery

Where the Android toolchain is available locally, the authoritative validation
is the real local Gradle build, not CI. Typical local checks:

- `BUILD_ABI=arm64-v8a ./gradlew :app:assembleDebug` for an installable debug
  APK;
- `BUILD_ABI=arm64-v8a ./gradlew :app:testDebugUnitTest` for JVM unit tests;
- targeted compile tasks (for example `:app:compileReleaseKotlin`) when a
  source-set boundary is involved.

Keep local builds scoped and fast; the arm64-v8a single-ABI debug build is the
default for validation and test delivery.

When the change needs real-device verification — keyboard or input-window
behavior, IME lifecycle, long-press, drag/drop, persistence in app settings,
Voice/ASR — compilation and unit tests are not proof. Deliver the built APK to
the user for device verification: give the APK path, its version identifier
and sha256, and state exactly which behaviors to check. An APK delivered for
installation or testing must use the repository's established signing
identity, and the final APK signature must be verified; an unsigned APK is an
intermediate build artifact, not a deliverable, unless the Task Contract
explicitly requests unsigned output. The debug build installs beside the
official app under its own `.debug` applicationId, so a
test APK does not replace the user's regular install. Then STOP and wait for
device results; do not represent an unverified behavior as fixed.

Do not trigger CI merely to obtain a test APK or to repeat a build that
already succeeded locally. When a deliverable APK is built locally and GitHub
delivery is required, upload that exact final signed local artifact; do not
rebuild the same APK in GitHub CI merely to obtain an artifact. The
repository's test and release APK workflows are for CI runs that the Task
Contract, a release gate, or an explicit user request actually requires.

When a test or device-acceptance artifact is handed off through a Git tag,
inspect the current workflow tag-trigger patterns first and choose a tag that
does not match a production release-workflow trigger. Test artifact
publication must not trigger release CI unless the Task Contract explicitly
requires it.

When an already-built local artifact only needs handoff, complete it as one
closed-loop task: existing artifact → verify provenance and identity → if
necessary and already authorized, use the repository's established signing
identity → verify the resulting artifact and signature → upload → verify the
hosted artifact is the exact intended artifact. Do not rebuild or trigger CI
merely to publish an existing artifact. Ordinary correctable signing or upload
mechanics within the already authorized scope are not architecture-level Hard
Stops; fix them and continue rather than opening an extra review round,
unless the fix would change behavior or authorization.

## CI autonomy boundary (mechanical repair, when CI is required)

See `fusion-controller/AGENTS.md` → 「Change Contract 与自主 CI 边界」 for the
repair boundary. This repository adds no separate policy; CI runs only when the
Task Contract, a release gate, a repository rule, or an explicit user request
requires it (see Local validation and APK delivery above). Do not impose an
arbitrary retry-count limit: the boundary is the nature of the change, not the
number of CI iterations.

Mechanical repairs here include syntax, missing or wrong imports, unambiguous
type/receiver corrections, unambiguous Android/Kotlin API/property naming,
formatting/lint failures, and test-source compilation fixes. STOP and request
review if a repair would or might change runtime, architecture or lifecycle,
persistence/transaction semantics, drag/drop, UI/product, Voice/ASR/provider or
normal Toolbar behavior, or would add a new dependency.

### Test rule

A failing test is not automatically a mechanical failure. STOP if the proposed
repair would change expected values, assertions, fixtures, behavioral
coordinates or inputs, semantic test setup, weaken/remove a test, or otherwise
change the test expectation to accommodate the implementation, unless
independent review establishes that the test itself is incorrect.

Do not fix a test merely to make CI green.

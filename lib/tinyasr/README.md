# tinyasr for Android

The arm64-v8a build embeds a second inference runtime because sherpa-onnx
does not read TZF. The user chooses Chinese INT4 and downloads or imports
`zh.tzf.gz` and `silero_vad.onnx.gz`. They stay compressed on disk and out
of the APK. The installer verifies the pinned files. Load inflates each to
its expected length and the engine copies its data. Recognition uses the
zh-Hans file API once at stop. Other ABIs show the model as unavailable.

## Build and corresponding source

From the Android source root, with Git, Bash, rustup and the project NDK, run

```sh
rustup toolchain install "$(cat lib/tinyasr/rust-version)" --profile minimal --target aarch64-linux-android
BUILD_ABI=arm64-v8a ./gradlew :app:assembleDebug
```

[build.sh](build.sh) checks out just the engine source at [revision](revision)
from [upstream](https://github.com/dkaraush/tinyasr). The same revision
generates the download address. The script checks the ELF load alignment and
exports. The wrapper checks API 10 before loading. A missing toolchain or
failed native step fails the arm64 build.

For every distribution identify the Android tag and commit (including the
Gradle scripts, this module and its consumer rules), all recursive gitlinks
including the Fusion addons commit, and the revision above. Attach the actual
`lib/tinyasr/build/native/tinyasr-<revision>.tar.gz` from that build alongside
the APK. It contains src, include, Cargo.toml, LICENSE and LICENSE-EXCEPTION.md.
To build from that archive if the upstream disappears, unpack into a clean
directory and use the same Cargo and NDK commands in build.sh with that
directory as src. The Rust crate has no Cargo dependencies.

## Terms

The combined APK is GPL version 3. Project source remains LGPL-2.1-or-later.
The tinyasr engine and Chinese model are GPL-3.0-or-later with the upstream
[additional permission](LICENSE-EXCEPTION.md). See [GPLv3](LICENSE-GPL-3.0).
Upstream reports training mainly on [YODAS v3](https://huggingface.co/datasets/espnet/yodas3)
(CC BY 3.0). Silero VAD is [MIT](LICENSE-Silero). Independent provenance
audit is incomplete. Do not bundle, mirror or re-host the weights.

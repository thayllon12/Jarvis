# Android

Bevy Android compilation requires Rust Android targets, Android SDK/NDK, JDK, target-specific linker configuration and an Android activity/package integration.

1. Install Android Studio SDK/NDK and JDK.
2. Add the required Rust target, e.g. `rustup target add aarch64-linux-android`.
3. Configure NDK clang linker for the selected target.
4. Validate desktop first with `cargo check --bin dev3d-editor`.
5. Follow the current Bevy Android packaging guide for the activity/Gradle layer before APK creation.

No APK is included and no physical-device test is claimed in this commit. Validate exact tool versions and packaging before release.

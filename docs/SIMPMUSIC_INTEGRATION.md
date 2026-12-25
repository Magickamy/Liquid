# SimpMusic / YouTube Music integration

This integration is based on the upstream SimpMusic source at:

- https://github.com/maxrave-dev/SimpMusic
- Pinned revision: `f94e80a4f607c1513c760d37bf555d70cc59f5df`

Initialize all upstream sources (including SimpMusic's nested `core` submodule) with:

```bash
git submodule update --init --recursive
```

## Integration boundaries

SimpMusic is a full Compose Multiplatform application split across Android, common, data, domain, media, and service modules. Liquid is a single-module Android application with an existing Media3 playback service and its own navigation, persistence, and visual system. The integration must therefore be performed as a staged port, not by replacing Liquid's application entry point or blindly including the upstream app module. The pinned SimpMusic revision targets Kotlin 2.5.0, Compose Multiplatform 1.13.0, Android Compose BOM 2026.11.01 (mapped to the Compose 1.13.0 UI line), Android compile SDK 37, and a Kotlin Multiplatform module graph. Liquid now uses Kotlin 2.5.0, Android Compose BOM 2026.11.01, AGP 9.4.1, Gradle 9.6.0, and compile SDK 37. The Android app uses AGP's built-in Kotlin support, the Kotlin Compose and serialization compiler plugins, KSP 2.3.15, Room 2.8.5 (to avoid the older Room/KSP `unexpected jvm signature V` failure), and the public Android Components variant API. Its YouTube scraper also depends on upstream `common`, `domain`, and `ktorExt` modules plus Ktor, QuickJS, PipePipe, and Brave extractors. A direct Gradle include would cause a broad toolchain migration and dependency collision risk. The implementation should isolate and adapt the required Android runtime surface first, upgrading the global toolchain only if compatibility testing proves it necessary.

The intended integration sequence is:

1. Bring in the upstream source and preserve its GPL notices and exact revision.
2. Identify and port the YouTube Music transport/scraper, playback, lyrics, account/session, library, playlist, and settings layers into Liquid-compatible Android modules.
3. Bridge playback through Liquid's Media3 session so Android media controls, queue, notifications, and the existing player remain authoritative.
4. Add the YouTube destination inside Audio and a dedicated YouTube Player settings destination.
5. Add YouTube Music For You and New Releases as independently selectable home-slider sources.
6. Add the upstream-inspired full-app Liquid Panel theme as a separate selectable visual style.
7. Add synchronized lyrics over a Gaussian-blurred now-playing artwork panel beside the home hero slider.
8. Validate phone, tablet, Android TV, and automotive head-unit layouts and run the complete CI build/test suite.

Do not treat a UI placeholder or a successful dependency resolution as a completed YouTube Music integration. Each feature must be connected to a working data/playback path and covered by tests.


## Android YouTube Music runtime bridge

The pinned scraper is wired as an isolated Android KMP library under `integration/`. It compiles the upstream common and Android source sets from the pinned Git submodules, while Liquid owns small compatibility modules for the shared logger/configuration, radio model, time helper, Ktor engine, safe request logging and Brotli decoding. The bridge targets API 24 so it does not raise Liquid's installation floor. It deliberately does not include the full SimpMusic app, Compose Multiplatform UI, Room database or navigation stack.

The scraper runtime is exposed to the app through `:simpmusic-scraper`; playback remains owned by Liquid's existing Media3 service. Authentication cookies must be stored only with `TokenStore.saveSecure`; never log cookies or authorization headers.


The Android build now uses AGP 9.4.1 and Gradle 9.6.0. Kotlin 2.5.0's official compatibility matrix supports AGP through 9.4.1 and Gradle through 9.8.1; AGP's built-in Kotlin dependency is aligned to 2.5.0 by the declared Compose/serialization compiler plugins. This keeps the build on a stable AGP release while updating the D8/R8 toolchain for the extractor dependencies.

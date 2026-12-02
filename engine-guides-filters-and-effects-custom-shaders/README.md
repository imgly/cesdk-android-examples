# Custom GLSL shaders

Draft Engine example. Call the suspending `customShaders(engine, imageUri, videoUri, exportMovie)` with an existing started engine. Pass an image URI; optionally pass a video URI to use video instead. Set `exportMovie = true` to export the feedback program before replacing it with the Backdrop filter.

The caller owns engine startup, updates, cancellation, shutdown, and returned buffers. The function dispatches foreground calls to the main thread. It creates a pixel-unit scene in video mode, an enabled composition group, a named media fill, and a two-pass feedback program. It checks repeated PNG bytes after a backward seek and returns feedback/Backdrop PNG buffers plus an optional one-second MP4.

The GLSL bodies are original tutorial code. The licensed Blur, Gray–Scott, and Fluid algorithms remain in `apps/cesdk_web_examples/guides-filters-and-effects-custom-shaders-browser/shaders/`. Retain their complete `THIRD_PARTY_NOTICES.md` when adapting those sources; this example does not duplicate them.

## Run the guide test

`CustomShaderGuideTest` in the smoke-tests app runs the guide with the local engine on an Android device or emulator. It checks the feedback and Backdrop captures using an image packaged with the app.

```bash
cd apps/cesdk_android
./gradlew :smoke-tests-app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=ly.img.editor.guides.CustomShaderGuideTest
```

Runtime GLSL compilation is included in the engine; use normal engine startup before calling the guide. The current Skia path uses rgba16f targets and reports Unsupported for rgba32f declarations. Current-source device/emulator runtime, seeking and video-export qualification is still in progress.

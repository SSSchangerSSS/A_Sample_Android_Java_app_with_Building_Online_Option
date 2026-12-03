# Native callback compilation fix

The reported Tapsell 1.3.0 compiler error requires `onAdClosed(AdShowCompletionState)` in `AdStateListener.Native`. The source template now forwards that callback to `Provider.Show.close`. The manager emits a non-terminal `native_closed` event with the completion value, without granting a reward or assuming the embedded Native container should be removed. Use `GameAds.hide()` or `destroy()` as before to release the slot. The exact visual semantics of the callback require device testing.

For an existing repository, update `tools/NativeSupport.java.in` and `app/src/main/java/com/example/test/ads/AdManager.java`. The Gradle generator tracks the template as an input. Do not edit the generated Java file in `app/build`. The optional test `tools/test_native_generator.py` checks the generated source using a synthetic JAR entry, not the real SDK. No change to XML, game, icon, signing, SDK versions, or manual workflow behavior.

Actual Android compilation and runtime are not verified in this environment.

# J.A.R.V.I.S. for Android (native app)

This is a native Android client for the Oracle-hosted JARVIS server. It is not a WebView/PWA. The app provides a native chat screen, tap-to-speak speech recognition, spoken replies, English/Tamil language selection, and conversation history stored locally on the phone.

## Build and install from Android Studio

1. Install Android Studio on your Mac (JDK 17 is required; Android Studio can install/configure it).
2. In Android Studio, choose **Open** and select this `android/` folder.
3. Let Gradle sync and install Android SDK Platform 35 if prompted.
4. Connect the Android phone by USB, enable Developer options and USB debugging, then press **Run** in Android Studio. You can also build a debug APK from **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
5. On the phone, keep Tailscale connected. Copy the private `https://…ts.net` URL shown by `sudo tailscale serve status` on the Oracle server into the app's server field and tap **Connect**.
6. Tap the microphone button and grant microphone permission. Use the language button to switch English/Tamil. Voice recognition availability depends on the Android speech service installed on the phone.

The app talks to `/api/chat` on the private Tailscale HTTPS endpoint. The Llama model remains on Oracle; the Android app does not contain model weights or a provider API key. Chat history stays in this app's local storage.

## Current scope and limitations

- Tap-to-speak only. No always-listening “Hey JARVIS” wake word.
- This initial native client is not registered as Android's default `VoiceInteractionService`; that is a separate Android integration and must be explicitly selected by the user in system settings.
- The local Llama 3.2 3B model is smaller and slower than cloud assistants.
- Keep the Oracle VM and Tailscale connection online while chatting.

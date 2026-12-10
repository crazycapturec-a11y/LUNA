# Luna — personal phone assistant prototype

This repository contains two things:

- `index.html`: the browser chat mockup. It is not able to control your phone. Its demo replies are not a local language model.
- `android/`: an early native Android prototype for phone actions. Its simple command interpreter runs locally. It can launch an installed app by name and, if you explicitly enable Luna's Android Accessibility service, propose one tap on visible text after showing a confirmation. It deliberately does not submit forms, send messages, purchase, or delete content.

## Android app

Open `android/` in Android Studio and build/install the `app` debug variant on an Android device (Android SDK and Gradle required). The app uses LiteRT-LM for local inference. On first launch, use **Choose local AI model** and select a compatible `.litertlm` model file. Model files are copied into Luna's private internal storage; they are not bundled into this repository or APK.

For a Galaxy A07 4G with 4 GB RAM, start with the **Gemma 3 1B IT int4** LiteRT model. Google describes this model as around 529 MB and recommends at least 4 GB memory; actual speed and memory headroom vary, so close other apps and use a short conversation context. Get a compatible `.litertlm` artifact from the [LiteRT Community Gemma3-1B-IT model page](https://huggingface.co/litert-community/Gemma3-1B-IT); follow that page's access/license requirements. The model download is separate from the app. Use internal storage for inference; the SD card is not extra working memory.

Grant microphone access only if you want voice input. Android's installed speech-recognition service may use the network depending on its settings/provider. Text generation runs locally after the model is selected. Speech output uses Android TTS. Enable **Luna app interaction** in Android Accessibility settings only if you want the optional visible-text tap action. Accessibility can expose sensitive on-screen content; only enable it if you trust the app. Each tap still requires confirmation, and sends, purchases, and deletes are not automated.

The Gradle build needs access to Google's Maven repository to resolve LiteRT-LM. The sandbox used to edit this project does not have Gradle/Android SDK installed, so the Android build has not been verified here; open it in Android Studio to sync and build. No model weights are stored in this repository.

## Browser mockup

Open `index.html` in a modern browser or serve the project with a static web server. The mockup can connect to an OpenAI-compatible API via Settings; that mode sends prompts and your configured API key directly to the provider. Without a provider it returns demo responses only. Browser voice support varies by browser.

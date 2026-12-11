# J.A.R.V.I.S. — personal assistant starter

J.A.R.V.I.S. includes a Node.js assistant server, a mobile-friendly web/PWA client, and a separate native Android client in [`android/`](android/). The Android project is a native app (not a WebView wrapper) that connects over private Tailscale HTTPS to the Oracle-hosted assistant. See [`android/README.md`](android/README.md) for Android Studio setup.

The server calls an OpenAI-compatible chat-completions endpoint, so it can use a local Ollama model without a provider API key. Voice chat uses speech recognition and text-to-speech available on the client device.

## Run locally

Requires Node.js 20+. Configure an API key in your shell (do not commit it), then run:

```sh
export AI_API_KEY='your-provider-key'
# Optional: AI_API_URL and AI_MODEL for a compatible provider
npm start
```

Open `http://localhost:3000`. Set `AI_API_KEY` on the Oracle server when deploying. Keep this service behind HTTPS and authentication or a private VPN; do not expose the unauthenticated demo directly to the public internet. The current prototype has no user accounts, persistent memory, device integrations, or action-taking tools.

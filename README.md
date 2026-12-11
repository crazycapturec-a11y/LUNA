# J.A.R.V.I.S. — personal assistant starter

A mobile-friendly, voice-enabled web chat prototype inspired by the fictional Iron Man assistant. It runs as a small Node.js service and calls an OpenAI-compatible chat-completions API from the server, so provider credentials are not exposed to the browser. Voice input uses the browser Web Speech API; replies can be read aloud by browser text-to-speech.

## Run locally

Requires Node.js 20+. Configure an API key in your shell (do not commit it), then run:

```sh
export AI_API_KEY='your-provider-key'
# Optional: AI_API_URL and AI_MODEL for a compatible provider
npm start
```

Open `http://localhost:3000`. Set `AI_API_KEY` on the Oracle server when deploying. Keep this service behind HTTPS and authentication or a private VPN; do not expose the unauthenticated demo directly to the public internet. The current prototype has no user accounts, persistent memory, device integrations, or action-taking tools.

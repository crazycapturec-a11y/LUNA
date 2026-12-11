package com.luna.jarvis;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int REQUEST_SPEECH = 41;
    private static final int REQUEST_MIC = 42;
    private static final String PREFS = "jarvis-native";
    private static final String CHAT_KEY = "chat";
    private static final String SERVER_KEY = "server";
    private static final String CYAN = "#58D9ED";
    private static final String BG = "#070B12";
    private static final String CARD = "#0C141C";

    private final List<JSONObject> messages = new ArrayList<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final android.os.Handler main = new android.os.Handler();
    private SharedPreferences prefs;
    private LinearLayout chatColumn;
    private ScrollView chatScroll;
    private EditText input;
    private EditText serverInput;
    private TextView status;
    private Button sendButton;
    private Button micButton;
    private TextToSpeech tts;
    private boolean voiceReplies = true;
    private String voiceLanguage = "en-US";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        buildScreen();
        loadConversation();
        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS) tts.setLanguage(Locale.forLanguageTag(voiceLanguage));
        });
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(14), dp(18), dp(10));
        root.setBackgroundColor(Color.parseColor(BG));
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("J.A.R.V.I.S.");
        title.setTextColor(Color.parseColor("#E5F3F5"));
        title.setTextSize(18);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, dp(42), 1));
        Button languageToggle = smallButton("EN");
        languageToggle.setOnClickListener(v -> {
            voiceLanguage = voiceLanguage.equals("en-US") ? "ta-IN" : "en-US";
            languageToggle.setText(voiceLanguage.equals("en-US") ? "EN" : "தமிழ்");
            status.setText(voiceLanguage.equals("en-US") ? "Voice language: English" : "Voice language: Tamil");
        });
        header.addView(languageToggle);
        Button voiceToggle = smallButton("Voice: ON");
        voiceToggle.setOnClickListener(v -> {
            voiceReplies = !voiceReplies;
            voiceToggle.setText(voiceReplies ? "Voice: ON" : "Voice: OFF");
        });
        header.addView(voiceToggle);
        root.addView(header);

        TextView subtitle = new TextView(this);
        subtitle.setText("PRIVATE ASSISTANT · ORACLE + LOCAL AI");
        subtitle.setTextColor(Color.parseColor(CYAN));
        subtitle.setTextSize(10);
        subtitle.setLetterSpacing(0.12f);
        root.addView(subtitle);

        LinearLayout connectRow = new LinearLayout(this);
        connectRow.setGravity(Gravity.CENTER_VERTICAL);
        connectRow.setPadding(0, dp(10), 0, dp(8));
        serverInput = new EditText(this);
        serverInput.setSingleLine(true);
        serverInput.setTextSize(12);
        serverInput.setTextColor(Color.WHITE);
        serverInput.setHintTextColor(Color.GRAY);
        serverInput.setHint("Paste your private https://…ts.net link");
        serverInput.setText(prefs.getString(SERVER_KEY, ""));
        serverInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        serverInput.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#31505B")));
        connectRow.addView(serverInput, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button connect = smallButton("Connect");
        connect.setOnClickListener(v -> saveServer());
        connectRow.addView(connect);
        root.addView(connectRow);

        status = new TextView(this);
        status.setText("Add your Tailscale HTTPS link to connect.");
        status.setTextColor(Color.parseColor("#91A9B2"));
        status.setTextSize(12);
        root.addView(status);

        chatScroll = new ScrollView(this);
        chatScroll.setFillViewport(true);
        chatColumn = new LinearLayout(this);
        chatColumn.setOrientation(LinearLayout.VERTICAL);
        chatColumn.setPadding(0, dp(12), 0, dp(10));
        chatScroll.addView(chatColumn);
        root.addView(chatScroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout composer = new LinearLayout(this);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        input = new EditText(this);
        input.setSingleLine(true);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(Color.GRAY);
        input.setHint("Message JARVIS…");
        input.setTextSize(15);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#31505B")));
        composer.addView(input, new LinearLayout.LayoutParams(0, dp(52), 1));
        micButton = smallButton("Speak");
        micButton.setOnClickListener(v -> startSpeech());
        composer.addView(micButton);
        sendButton = smallButton("Send");
        sendButton.setTextColor(Color.parseColor(BG));
        sendButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor(CYAN)));
        sendButton.setOnClickListener(v -> sendMessage());
        composer.addView(sendButton);
        root.addView(composer);
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) { sendMessage(); return true; }
            return false;
        });

        Button clear = smallButton("Clear conversation on this phone");
        clear.setOnClickListener(v -> clearConversation());
        root.addView(clear);
    }

    private Button smallButton(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextAllCaps(false);
        button.setTextSize(11);
        button.setTextColor(Color.parseColor("#D6FBFF"));
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#142630")));
        return button;
    }

    private void saveServer() {
        String value = serverInput.getText().toString().trim().replaceAll("/+$", "");
        if (!value.startsWith("https://")) {
            status.setText("Use the full private HTTPS link from Tailscale Serve.");
            return;
        }
        prefs.edit().putString(SERVER_KEY, value).apply();
        status.setText("Connected to your private JARVIS server.");
        input.requestFocus();
    }

    private void sendMessage() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) return;
        String base = prefs.getString(SERVER_KEY, "");
        if (base.isEmpty()) {
            status.setText("Paste your private HTTPS link above, then tap Connect.");
            return;
        }
        input.setText("");
        addMessage("user", text, true);
        sendButton.setEnabled(false);
        status.setText("JARVIS is thinking…");
        JSONObject requestBody = new JSONObject();
        JSONArray payload = new JSONArray();
        synchronized (messages) {
            int start = Math.max(0, messages.size() - 28);
            for (int i = start; i < messages.size(); i++) payload.put(messages.get(i));
        }
        try { requestBody.put("messages", payload); }
        catch (Exception ignored) { }

        worker.execute(() -> {
            String reply = null;
            String failure = null;
            HttpURLConnection connection = null;
            try {
                URL url = new URL(base + "/api/chat");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(120000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] body = requestBody.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream out = connection.getOutputStream()) { out.write(body); }
                int code = connection.getResponseCode();
                InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
                StringBuilder responseText = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) responseText.append(line);
                }
                JSONObject json = new JSONObject(responseText.toString());
                if (code >= 400) throw new IllegalStateException(json.optString("error", "Server returned " + code));
                reply = json.optString("reply", "I couldn't form a response.");
            } catch (Exception error) {
                failure = error.getMessage() == null ? "Could not reach JARVIS. Check Tailscale and the server." : error.getMessage();
            } finally {
                if (connection != null) connection.disconnect();
            }
            final String answer = reply;
            final String errorText = failure;
            main.post(() -> {
                sendButton.setEnabled(true);
                if (errorText != null) {
                    status.setText("Connection issue — check Tailscale and the server.");
                    addMessage("assistant", errorText, false);
                } else {
                    addMessage("assistant", answer, true);
                    status.setText("Connected · local AI on Oracle");
                    if (voiceReplies && tts != null) {
                        tts.setLanguage(Locale.forLanguageTag(voiceLanguage));
                        tts.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "jarvis-reply");
                    }
                }
            });
        });
    }

    private void addMessage(String role, String text, boolean persist) {
        TextView bubble = new TextView(this);
        bubble.setText((role.equals("user") ? "YOU\n" : "JARVIS\n") + text);
        bubble.setTextColor(Color.parseColor("#E5F3F5"));
        bubble.setTextSize(15);
        bubble.setLineSpacing(dp(3), 1f);
        bubble.setPadding(dp(14), dp(11), dp(14), dp(12));
        GradientDrawable bubbleBackground = new GradientDrawable();
        bubbleBackground.setColor(Color.parseColor(role.equals("user") ? "#102128" : CARD));
        bubbleBackground.setCornerRadius(dp(14));
        bubbleBackground.setStroke(dp(1), Color.parseColor(role.equals("user") ? "#1B4B56" : "#182630"));
        bubble.setBackground(bubbleBackground);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(9));
        chatColumn.addView(bubble, params);
        chatScroll.post(() -> chatScroll.fullScroll(ScrollView.FOCUS_DOWN));
        if (persist && (role.equals("user") || role.equals("assistant"))) {
            try {
                JSONObject item = new JSONObject();
                item.put("role", role);
                item.put("content", text);
                synchronized (messages) {
                    messages.add(item);
                    while (messages.size() > 60) messages.remove(0);
                    saveConversationLocked();
                }
            } catch (Exception ignored) { }
        }
    }

    private void loadConversation() {
        try {
            JSONArray saved = new JSONArray(prefs.getString(CHAT_KEY, "[]"));
            int start = Math.max(0, saved.length() - 60);
            for (int i = start; i < saved.length(); i++) {
                JSONObject item = saved.getJSONObject(i);
                String role = item.optString("role");
                String content = item.optString("content");
                if ((role.equals("user") || role.equals("assistant")) && !content.isEmpty()) {
                    messages.add(item);
                    addMessage(role, content, false);
                }
            }
            if (messages.isEmpty()) addMessage("assistant", "Good day. I’m online and ready. What can I help you with?", false);
        } catch (Exception error) {
            addMessage("assistant", "Good day. I’m online and ready. What can I help you with?", false);
        }
    }

    private void saveConversationLocked() {
        JSONArray array = new JSONArray();
        for (JSONObject item : messages) array.put(item);
        prefs.edit().putString(CHAT_KEY, array.toString()).apply();
    }

    private void clearConversation() {
        synchronized (messages) { messages.clear(); saveConversationLocked(); }
        chatColumn.removeAllViews();
        addMessage("assistant", "Conversation cleared. Ready when you are.", false);
    }

    private void startSpeech() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_MIC);
            return;
        }
        launchSpeechRecognizer();
    }

    private void launchSpeechRecognizer() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLanguage);
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to JARVIS");
        try { startActivityForResult(intent, REQUEST_SPEECH); }
        catch (Exception error) { Toast.makeText(this, "Speech recognition is unavailable on this phone.", Toast.LENGTH_LONG).show(); }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_MIC && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) launchSpeechRecognizer();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_SPEECH && resultCode == RESULT_OK && data != null) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) input.setText(results.get(0));
        }
    }

    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        if (tts != null) { tts.stop(); tts.shutdown(); }
        super.onDestroy();
    }
}

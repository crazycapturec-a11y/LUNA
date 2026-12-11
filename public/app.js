const form = document.querySelector('#form');
const input = document.querySelector('#input');
const chat = document.querySelector('#chat');
const mic = document.querySelector('#mic');
const installButton = document.querySelector('#install');
const clearButton = document.querySelector('#clear');
const voiceLang = document.querySelector('#voice-lang');
const STORAGE_KEY = 'jarvis-chat-v1';
let history = [];
let installPrompt;

function renderMessage(text, who, save = true) {
  const item = document.createElement('div');
  item.className = `message ${who}`;
  const tag = document.createElement('span');
  tag.className = 'tag';
  tag.textContent = who === 'user' ? 'YOU' : 'JARVIS';
  const body = document.createElement('p');
  body.textContent = text;
  item.append(tag, body);
  chat.append(item);
  chat.scrollTop = chat.scrollHeight;
  if (save) saveHistory();
  return item;
}

function saveHistory() {
  try { localStorage.setItem(STORAGE_KEY, JSON.stringify(history)); } catch { /* Storage may be disabled. */ }
}

function restoreHistory() {
  try {
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) || '[]');
    if (!Array.isArray(saved)) return;
    history = saved.filter(m => m && ['user', 'assistant'].includes(m.role) && typeof m.content === 'string').slice(-30);
    if (history.length) {
      chat.replaceChildren();
      for (const message of history) renderMessage(message.content, message.role, false);
    }
  } catch { history = []; }
}

restoreHistory();

form.addEventListener('submit', async event => {
  event.preventDefault();
  const text = input.value.trim();
  if (!text) return;
  input.value = '';
  history.push({ role: 'user', content: text });
  history = history.slice(-30);
  renderMessage(text, 'user');
  const pending = renderMessage('One moment…', 'assistant', false);
  const send = form.querySelector('.send');
  send.disabled = true;
  try {
    const response = await fetch('/api/chat', {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ messages: history })
    });
    const data = await response.json();
    if (!response.ok) throw new Error(data.error || 'Request failed');
    pending.querySelector('p').textContent = data.reply;
    history.push({ role: 'assistant', content: data.reply });
    history = history.slice(-30);
    saveHistory();
    if ('speechSynthesis' in window) {
      speechSynthesis.cancel();
      const utterance = new SpeechSynthesisUtterance(data.reply);
      utterance.lang = voiceLang.value;
      speechSynthesis.speak(utterance);
    }
  } catch (error) {
    pending.querySelector('p').textContent = error.message;
    history.pop();
    saveHistory();
  } finally {
    send.disabled = false;
    input.focus();
  }
});

const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
if (SpeechRecognition) {
  const recognition = new SpeechRecognition();
  recognition.interimResults = false;
  recognition.continuous = false;
  recognition.onresult = event => {
    input.value = event.results[0][0].transcript;
    form.requestSubmit();
  };
  recognition.onend = () => mic.classList.remove('active');
  recognition.onerror = () => mic.classList.remove('active');
  mic.addEventListener('click', () => {
    try {
      recognition.lang = voiceLang.value;
      mic.classList.add('active');
      recognition.start();
    } catch { mic.classList.remove('active'); }
  });
} else {
  mic.title = 'Voice recognition is not supported in this browser';
  mic.addEventListener('click', () => renderMessage('Voice input is not supported by this browser. Try Chrome on Android.', 'assistant'));
}

clearButton.addEventListener('click', () => {
  history = [];
  localStorage.removeItem(STORAGE_KEY);
  chat.replaceChildren();
  renderMessage('Conversation cleared. Ready when you are.', 'assistant', false);
});

window.addEventListener('beforeinstallprompt', event => {
  event.preventDefault();
  installPrompt = event;
  installButton.hidden = false;
});
installButton.addEventListener('click', async () => {
  if (!installPrompt) return;
  installPrompt.prompt();
  await installPrompt.userChoice;
  installPrompt = undefined;
  installButton.hidden = true;
});
window.addEventListener('appinstalled', () => { installButton.hidden = true; });
if ('serviceWorker' in navigator && location.protocol === 'https:') {
  window.addEventListener('load', () => navigator.serviceWorker.register('/sw.js').catch(() => {}));
}

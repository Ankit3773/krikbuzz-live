// Bonus: ask by voice. The browser turns speech into text (it may send the audio to its maker's servers), the
// text goes through the same Ask as typing, and answers can be read aloud. No support → no buttons.
import { askThis, show } from './ask.js';
import { el } from './dom.js';

const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition;
const KEY = 'krikbuzz.readAloud';
const ERRORS = {
  'not-allowed': 'Microphone access is blocked. Allow it in your browser settings, or type your question.',
  'service-not-allowed': "This browser doesn't allow voice input here. Type your question instead.",
  'audio-capture': 'No microphone was found. Type your question instead.',
  'no-speech': "Didn't hear anything. Tap the mic and try again.",
  network: 'Voice needs an internet connection. Type your question instead.',
};
let listening = null; // the active recognition, or null

export function initVoice() {
  if ('speechSynthesis' in window) {
    el('speak-row').hidden = false;
    el('speak-toggle').checked = saved();
    el('speak-toggle').addEventListener('change', () => {
      save(el('speak-toggle').checked);
      if (!el('speak-toggle').checked) speechSynthesis.cancel();
    });
  }
  if (!Recognition) return;
  el('mic-btn').hidden = false;
  el('mic-btn').addEventListener('click', () => (listening ? listening.stop() : listen()));
}

/** Reads an answer aloud if the fan switched that on. */
export function readAloud(text) {
  if (!('speechSynthesis' in window) || !el('speak-toggle').checked) return;
  speechSynthesis.cancel();
  const speech = new SpeechSynthesisUtterance(text);
  speech.lang = 'en-IN';
  speechSynthesis.speak(speech);
}

function listen() {
  if ('speechSynthesis' in window) speechSynthesis.cancel(); // don't let the mic hear the last answer
  const recognition = new Recognition();
  recognition.lang = 'en-IN';
  recognition.interimResults = false;
  recognition.maxAlternatives = 1;
  let settled = false; // got a question or a specific error
  recognition.onresult = (event) => {
    const question = event.results[0][0].transcript.trim();
    if (question) { settled = true; askThis(question.slice(0, 300)); }
  };
  recognition.onerror = (event) => {
    settled = true;
    if (event.error === 'aborted') show('');
    else show(ERRORS[event.error] ?? "Voice input didn't work. Type your question instead.");
  };
  recognition.onend = () => {
    setListening(null);
    if (!settled) show(ERRORS['no-speech']);
  };
  try {
    recognition.start();
    setListening(recognition);
    show('Listening… ask your question.');
  } catch {
    setListening(null);
    show("Voice input didn't start. Type your question instead.");
  }
}

function setListening(recognition) {
  listening = recognition;
  el('mic-btn').setAttribute('aria-pressed', String(Boolean(recognition)));
}

function saved() {
  try { return localStorage.getItem(KEY) === 'on'; } catch { return false; }
}

function save(on) {
  try { localStorage.setItem(KEY, on ? 'on' : 'off'); } catch { /* storage blocked: lasts until reload */ }
}

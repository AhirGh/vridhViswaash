import { SpeechRecognition as NativeSTT } from "@capacitor-community/speech-recognition";
import { TextToSpeech as NativeTTS } from "@capacitor-community/text-to-speech";
import type { Lang } from "./api";
import { speechLocale } from "./i18n";
import { isNativeApp } from "./platform";

/* Speech in and out.
 * - In the Android app: the phone's own speech recognizer and text-to-speech (Android WebView has no Web Speech API).
 * - In a browser: Chrome's Web Speech API. Chrome on Android supports bn-IN, hi-IN and en-IN; it needs HTTPS or localhost. */

function nativeListen(lang: Lang, h: ListenHandlers): () => void {
  let cancelled = false;
  void (async () => {
    try {
      const perm = await NativeSTT.checkPermissions();
      if (perm.speechRecognition !== "granted") {
        const asked = await NativeSTT.requestPermissions();
        if (asked.speechRecognition !== "granted") {
          h.onError("not-allowed");
          return;
        }
      }
      const res = await NativeSTT.start({ language: speechLocale(lang), maxResults: 1, partialResults: false, popup: false });
      const text = res.matches?.[0]?.trim();
      if (!cancelled && text) h.onFinal(text);
    } catch {
      if (!cancelled) h.onError("no-speech");
    } finally {
      if (!cancelled) h.onEnd();
    }
  })();
  return () => {
    cancelled = true;
    void NativeSTT.stop().catch(() => {});
  };
}

interface RecognitionResult {
  isFinal: boolean;
  0: { transcript: string };
}
interface RecognitionEvent {
  resultIndex: number;
  results: ArrayLike<RecognitionResult>;
}
interface Recognition {
  lang: string;
  interimResults: boolean;
  continuous: boolean;
  maxAlternatives: number;
  onresult: ((e: RecognitionEvent) => void) | null;
  onerror: ((e: { error: string }) => void) | null;
  onend: (() => void) | null;
  start(): void;
  stop(): void;
  abort(): void;
}

function recognitionCtor(): (new () => Recognition) | undefined {
  const w = window as unknown as { SpeechRecognition?: new () => Recognition; webkitSpeechRecognition?: new () => Recognition };
  return w.SpeechRecognition ?? w.webkitSpeechRecognition;
}

export function canListen(): boolean {
  if (isNativeApp()) return true;
  return Boolean(recognitionCtor()) && window.isSecureContext;
}

export interface ListenHandlers {
  onInterim(text: string): void;
  onFinal(text: string): void;
  /** "no-speech", "not-allowed", "network", ... */
  onError(code: string): void;
  onEnd(): void;
}

/** Listens for one sentence. Returns a function that stops listening. */
export function listen(lang: Lang, h: ListenHandlers): () => void {
  if (isNativeApp()) return nativeListen(lang, h);
  const Ctor = recognitionCtor();
  if (!Ctor) {
    h.onError("unsupported");
    h.onEnd();
    return () => {};
  }
  const rec = new Ctor();
  rec.lang = speechLocale(lang);
  rec.interimResults = true;
  rec.continuous = false;
  rec.maxAlternatives = 1;
  let finalText = "";
  rec.onresult = (e) => {
    let interim = "";
    for (let i = e.resultIndex; i < e.results.length; i++) {
      const r = e.results[i];
      if (r.isFinal) finalText += r[0].transcript;
      else interim += r[0].transcript;
    }
    if (interim) h.onInterim(finalText + interim);
  };
  rec.onerror = (e) => h.onError(e.error);
  rec.onend = () => {
    if (finalText.trim()) h.onFinal(finalText.trim());
    h.onEnd();
  };
  try {
    rec.start();
  } catch {
    h.onError("start-failed");
    h.onEnd();
  }
  return () => rec.abort();
}

function pickVoice(lang: Lang): SpeechSynthesisVoice | undefined {
  const voices = window.speechSynthesis?.getVoices() ?? [];
  const locale = speechLocale(lang).toLowerCase();
  return (
    voices.find((v) => v.lang.toLowerCase().replace("_", "-") === locale) ??
    voices.find((v) => v.lang.toLowerCase().startsWith(lang))
  );
}

export function canSpeak(): boolean {
  return isNativeApp() || "speechSynthesis" in window;
}

/** Speaks text sentence by sentence (Chrome on Android cuts off long utterances). Resolves when done. */
export async function speak(text: string, lang: Lang, rate = 0.95): Promise<void> {
  if (!text.trim()) return;
  if (isNativeApp()) {
    try {
      await NativeTTS.stop();
      await NativeTTS.speak({ text, lang: speechLocale(lang), rate, pitch: 1, volume: 1, category: "playback" });
    } catch {
      // Voice for this language missing on the phone: the text is still on screen.
    }
    return;
  }
  if (!("speechSynthesis" in window)) return;
  const synth = window.speechSynthesis;
  synth.cancel();
  const parts = text.match(/[^.!?।]+[.!?।]*/g)?.map((s) => s.trim()).filter(Boolean) ?? [text];
  const voice = pickVoice(lang);
  return new Promise((resolve) => {
    let left = parts.length;
    const finish = () => {
      left -= 1;
      if (left <= 0) resolve();
    };
    // Safety net: some browsers never fire onend.
    const timer = window.setTimeout(resolve, 2000 + text.length * 120);
    for (const part of parts) {
      const u = new SpeechSynthesisUtterance(part);
      u.lang = speechLocale(lang);
      if (voice) u.voice = voice;
      u.rate = rate;
      u.onend = () => {
        finish();
        if (left <= 0) window.clearTimeout(timer);
      };
      u.onerror = u.onend;
      synth.speak(u);
    }
  });
}

export function stopSpeaking(): void {
  if (isNativeApp()) void NativeTTS.stop().catch(() => {});
  else if ("speechSynthesis" in window) window.speechSynthesis.cancel();
}

// Chrome loads voices asynchronously; touching getVoices early warms the list.
if (typeof window !== "undefined" && !isNativeApp() && "speechSynthesis" in window) {
  window.speechSynthesis.getVoices();
  window.speechSynthesis.addEventListener?.("voiceschanged", () => window.speechSynthesis.getVoices());
}

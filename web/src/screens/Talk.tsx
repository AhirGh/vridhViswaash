import { useCallback, useEffect, useRef, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { api, dial, type ClientAction, type PendingAction } from "../api";
import { t, type Key } from "../i18n";
import { useAppState, useLang } from "../state";
import { canListen, listen, speak, stopSpeaking } from "../voice";
import { CloseIcon, MicIcon, SendIcon } from "../Icons";
import { ConfirmCard } from "../components/ConfirmCard";

type Status = "idle" | "listening" | "thinking" | "speaking";
interface Msg { id: number; from: "saathi" | "me"; text: string }
interface Note { text: string; tone: "green" | "amber" }

let msgId = 0;

export function Talk() {
  const { state } = useAppState(0);
  const [lang] = useLang(state?.elder.language);
  const [params] = useSearchParams();
  const navigate = useNavigate();

  const [msgs, setMsgs] = useState<Msg[]>([]);
  const [status, setStatus] = useState<Status>("idle");
  const [interim, setInterim] = useState("");
  const [card, setCard] = useState<PendingAction | null>(null);
  const [busy, setBusy] = useState(false);
  const [notes, setNotes] = useState<Note[]>([]);
  const [mode, setMode] = useState<"claude" | "offline" | null>(null);
  const [problem, setProblem] = useState<Key | null>(canListen() ? null : "noSpeech");
  const [slow, setSlow] = useState(false);
  const [typed, setTyped] = useState("");
  const [seconds, setSeconds] = useState(0);

  const convId = useRef<string | undefined>(undefined);
  const stopListen = useRef<(() => void) | undefined>(undefined);
  const lastReply = useRef("");
  const started = useRef(false);
  const mounted = useRef(true);
  const chatEnd = useRef<HTMLDivElement>(null);
  const live = useRef({ lang, slow });
  live.current = { lang, slow };

  useEffect(() => {
    mounted.current = true;
    const id = window.setInterval(() => setSeconds((s) => s + 1), 1000);
    return () => {
      mounted.current = false;
      window.clearInterval(id);
      stopListen.current?.();
      stopSpeaking();
    };
  }, []);

  useEffect(() => {
    // Newer browsers return a Promise here; an effect must not return it.
    void chatEnd.current?.scrollIntoView({ behavior: "smooth" });
  }, [msgs, interim, card]);

  const push = (from: Msg["from"], text: string) => setMsgs((m) => [...m, { id: ++msgId, from, text }]);
  const note = (n: Note) => setNotes((list) => [...list, n]);

  const say = useCallback(async (text: string) => {
    push("saathi", text);
    lastReply.current = text;
    setStatus("speaking");
    await speak(text, live.current.lang, live.current.slow ? 0.75 : 0.95);
    if (mounted.current) setStatus("idle");
  }, []);

  const handleActions = (actions: ClientAction[]) => {
    for (const a of actions) {
      if (a.type === "confirm") setCard(a.pending);
      if (a.type === "done") {
        setCard(null);
        note({ text: a.text, tone: "green" });
      }
      if (a.type === "sos") note({ text: "SOS", tone: "amber" });
      if (a.type === "call") note({ text: t(live.current.lang, "calling", { name: a.name }), tone: "green" });
    }
  };

  const startListening = useCallback(() => {
    if (!canListen()) {
      setProblem("noSpeech");
      return;
    }
    stopSpeaking();
    stopListen.current?.();
    setInterim("");
    setStatus("listening");
    stopListen.current = listen(live.current.lang, {
      onInterim: setInterim,
      onFinal: (text) => {
        setInterim("");
        void send(text);
      },
      onError: (code) => {
        if (code === "not-allowed" || code === "service-not-allowed") setProblem("micBlocked");
        else if (code === "unsupported") setProblem("noSpeech");
      },
      onEnd: () => setStatus((s) => (s === "listening" ? "idle" : s)),
    });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const send = async (text: string) => {
    const clean = text.trim();
    if (!clean) return;
    stopListen.current?.();
    push("me", clean);
    setStatus("thinking");
    try {
      const r = await api.talk(clean, live.current.lang, convId.current);
      convId.current = r.conversationId;
      setMode(r.mode);
      handleActions(r.actions);
      // If she answered the card by voice, the card should go away.
      if (!r.actions.some((a) => a.type === "confirm")) {
        const s = await api.state().catch(() => null);
        setCard((c) => (c && s && !s.pending.some((p) => p.id === c.id) ? null : c));
      }
      await say(r.reply);
      if (!mounted.current) return;
      const call = r.actions.find((a): a is Extract<ClientAction, { type: "call" }> => a.type === "call");
      if (call) {
        dial(call.phone);
        return;
      }
      const asks = /[?？]\s*$/.test(r.reply) || r.actions.some((a) => a.type === "confirm");
      if (asks && canListen()) startListening();
    } catch {
      if (mounted.current) await say(t(live.current.lang, "serverDown"));
    }
  };

  // Greet once the profile has loaded, then listen or ask, as the home screen requested.
  useEffect(() => {
    if (!state || started.current) return;
    started.current = true;
    const firstName = state.elder.name.split(" ")[0];
    void (async () => {
      if (params.get("ask") === "doctor") {
        await send(t(lang, "askDoctor"));
        return;
      }
      await say(t(lang, "greeting", { name: firstName }));
      if (params.get("listen") && mounted.current) startListening();
    })();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [state]);

  const answerCard = async (yes: boolean) => {
    if (!card) return;
    stopListen.current?.();
    setBusy(true);
    const c = card;
    try {
      if (yes) {
        await api.confirm(c.id);
        note({ text: c.kind === "book_appointment" ? `${c.payload.doctorName} ✓` : `₹${c.payload.total} ✓`, tone: "green" });
        setCard(null);
        await say(t(lang, c.kind === "book_appointment" ? "doneBooked" : "doneOrdered"));
      } else {
        await api.cancel(c.id);
        setCard(null);
        await say(t(lang, "cancelled"));
      }
    } catch {
      setCard(null);
      await say(t(lang, "couldNot"));
    } finally {
      setBusy(false);
    }
  };

  const family = state?.contacts.find((c) => c.role === "family") ?? state?.contacts[0];
  const mmss = `${String(Math.floor(seconds / 60)).padStart(2, "0")}:${String(seconds % 60).padStart(2, "0")}`;
  const statusText =
    status === "listening" ? t(lang, "listening") : status === "thinking" ? t(lang, "thinking") : status === "speaking" ? t(lang, "speaking") : t(lang, "tapMic");

  return (
    <main className="elder" style={{ height: "100dvh" }}>
      <div className="between" style={{ alignItems: "center" }}>
        <div className="display" style={{ fontSize: 20 }}>{t(lang, "talkTitle")}</div>
        <div className="row" style={{ alignItems: "center", gap: 10 }}>
          <div className="live"><span className="dot" />Live · {mmss}</div>
          <button className="icon-btn" aria-label={t(lang, "home")} onClick={() => navigate("/")}><CloseIcon size={20} /></button>
        </div>
      </div>

      <div style={{ display: "flex", flexDirection: "column", alignItems: "center", gap: 10 }}>
        <div className={`bars${status === "listening" || status === "speaking" ? " on" : ""}`} role="img" aria-label={statusText}>
          {Array.from({ length: 15 }, (_, i) => <span key={i} />)}
        </div>
        <div className="muted" style={{ fontSize: 16 }} aria-live="polite">{statusText}</div>
        {mode === "offline" && <span className="chip plain">{t(lang, "offline")}</span>}
      </div>

      {problem && <div className="note">{t(lang, problem)}</div>}

      <div className="chat">
        {msgs.map((m) => (
          <div key={m.id} className={`bubble ${m.from}`}>{m.text}</div>
        ))}
        {interim && <div className="bubble me interim">{interim}</div>}
        {card && <ConfirmCard pending={card} lang={lang} busy={busy} onYes={() => answerCard(true)} onNo={() => answerCard(false)} />}
        <div ref={chatEnd} />
      </div>

      {notes.length > 0 && (
        <div className="notes">
          <div className="small" style={{ fontWeight: 600 }}>{t(lang, "noting")}</div>
          <div className="chips">
            {notes.map((n, i) => <span key={i} className={`chip${n.tone === "amber" ? " amber" : ""}`}>{n.text}</span>)}
          </div>
        </div>
      )}

      <div className="row" style={{ alignItems: "center", gap: 14 }}>
        <button
          className={`mic-btn small${status === "listening" ? " active" : ""}`}
          aria-label={t(lang, "tapMic")}
          onClick={() => (status === "listening" ? stopListen.current?.() : startListening())}
        >
          <MicIcon size={38} />
        </button>
        <form
          className="type-row"
          style={{ flex: 1 }}
          onSubmit={(e) => {
            e.preventDefault();
            const v = typed;
            setTyped("");
            void send(v);
          }}
        >
          <input value={typed} onChange={(e) => setTyped(e.target.value)} placeholder={t(lang, "typeHere")} aria-label={t(lang, "typeHere")} />
          <button className="icon-btn" style={{ width: 56, height: 56, borderRadius: 16 }} aria-label={t(lang, "send")} disabled={status === "thinking"}>
            <SendIcon size={22} />
          </button>
        </form>
      </div>

      <div className="row" style={{ gap: 10 }}>
        <button
          className="btn"
          style={{ fontSize: 17, fontWeight: 500 }}
          onClick={() => {
            const next = !slow;
            setSlow(next);
            if (lastReply.current) void speak(lastReply.current, lang, next ? 0.75 : 0.95);
          }}
        >
          {t(lang, slow ? "speakNormal" : "speakSlower")}
        </button>
        <button className="btn btn-green" style={{ fontSize: 17 }} disabled={!family} onClick={() => family && dial(family.phone)}>
          {t(lang, "talkToPerson")}
        </button>
      </div>
    </main>
  );
}

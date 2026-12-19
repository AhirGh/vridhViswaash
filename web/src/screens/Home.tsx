import { useEffect, useRef, useState } from "react";
import { scheduleMedicineReminders } from "../reminders";
import { Link, useNavigate } from "react-router-dom";
import { api, dial, type AppState, type Lang, type MedicineToday } from "../api";
import { LANG_LABEL, fmtClock, fmtDate, fmtSlot, greetingKey, t } from "../i18n";
import { useAppState, useLang } from "../state";
import { CalendarIcon, ClockIcon, MicIcon, PhoneIcon } from "../Icons";
import { SosButton } from "../components/SosButton";

/** The dose time to show on the home card: the earliest one due now, else the next one later today. */
function nextDose(meds: MedicineToday[]) {
  const all = meds.flatMap((m) => m.doses.map((d) => ({ med: m, ...d })));
  const due = all.filter((d) => d.status === "due" || d.status === "snoozed").sort((a, b) => a.time.localeCompare(b.time));
  const upcoming = all.filter((d) => d.status === "upcoming").sort((a, b) => a.time.localeCompare(b.time));
  const pick = due[0] ?? upcoming[0];
  if (!pick) return null;
  const group = (due[0] ? due : upcoming).filter((d) => d.time === pick.time);
  return { time: pick.time, isDue: Boolean(due[0]), items: group };
}

function MedicineCard({ state, lang, onChange }: { state: AppState; lang: Lang; onChange: () => void }) {
  const [busy, setBusy] = useState(false);
  const next = nextDose(state.medicinesToday);

  if (!next) {
    return (
      <div className="card-green med-card">
        <div className="label-green">{t(lang, "allDone")}</div>
      </div>
    );
  }

  const act = async (kind: "taken" | "later") => {
    setBusy(true);
    try {
      await Promise.all(next.items.map((d) => (kind === "taken" ? api.taken(d.med.id, d.time) : api.later(d.med.id, d.time))));
      onChange();
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="card-green med-card">
      <div className={`label-green${next.isDue ? " label-amber" : ""}`}>
        <ClockIcon size={20} />
        {next.isDue ? t(lang, "dueNow") : t(lang, "next")} · {fmtClock(lang, next.time)}
      </div>
      <div className="med-title">{next.items.map((d) => d.med.name).join(", ")}</div>
      <div className="row" style={{ gap: 10 }}>
        <button className="btn btn-green" disabled={busy} onClick={() => act("taken")}>
          {t(lang, "taken")}
        </button>
        {next.isDue && (
          <button className="btn" disabled={busy} onClick={() => act("later")}>
            {t(lang, "later")}
          </button>
        )}
      </div>
    </div>
  );
}

export function Home() {
  const { state, error, refresh } = useAppState(15000);
  const [lang, setLang] = useLang(state?.elder.language);
  const navigate = useNavigate();

  // In the Android app, keep the phone's medicine alarms in step with her schedule.
  const alarmKey = state ? `${lang}|${state.medicinesToday.map((m) => m.name + m.times.join()).join(";")}` : "";
  const scheduled = useRef("");
  useEffect(() => {
    if (!state || scheduled.current === alarmKey) return;
    scheduled.current = alarmKey;
    void scheduleMedicineReminders(state.medicinesToday, lang).catch(() => {});
  }, [alarmKey, state, lang]);

  if (!state) {
    return (
      <div className="elder">
        <div className="hint" style={{ marginTop: 80 }}>{error ? t(lang, "serverDown") : "…"}</div>
        {error && <Link to="/settings" className="footer-link">{t(lang, "settings")}</Link>}
      </div>
    );
  }

  const firstName = state.elder.name.split(" ")[0];
  const family = state.contacts.find((c) => c.role === "family") ?? state.contacts[0];
  const appt = state.appointments[0];

  return (
    <main className="elder">
      <div className="between">
        <div>
          <div style={{ fontSize: 18 }} className="muted">{t(lang, greetingKey())}</div>
          <h1 className="h1">{firstName}</h1>
          <div style={{ fontSize: 16, marginTop: 4 }} className="muted">{fmtDate(lang)}</div>
        </div>
        <select className="pill-select" value={lang} onChange={(e) => setLang(e.target.value as Lang)} aria-label="Language">
          {(Object.keys(LANG_LABEL) as Lang[]).map((l) => (
            <option key={l} value={l}>{LANG_LABEL[l]}</option>
          ))}
        </select>
      </div>

      <div className="card mic-card">
        <button className="mic-btn" aria-label={t(lang, "tapAndSpeak")} onClick={() => navigate("/talk?listen=1")}>
          <MicIcon size={60} />
        </button>
        <div className="mic-title">{t(lang, "tapAndSpeak")}</div>
        <div className="hint">{t(lang, "tryHint", { family: family?.name ?? "" })}</div>
      </div>

      <MedicineCard state={state} lang={lang} onChange={refresh} />

      <div className="row">
        {family && (
          <button className="tile" onClick={() => dial(family.phone)}>
            <PhoneIcon size={28} stroke="var(--green)" />
            {t(lang, "call", { name: family.name })}
          </button>
        )}
        {appt ? (
          <button className="tile" onClick={() => navigate("/talk?listen=1")}>
            <CalendarIcon size={28} stroke="var(--green)" />
            {appt.doctorName}, {fmtSlot(lang, appt.time)}
          </button>
        ) : (
          <button className="tile" onClick={() => navigate("/talk?ask=doctor")}>
            <CalendarIcon size={28} stroke="var(--green)" />
            {t(lang, "bookDoctor")}
          </button>
        )}
      </div>

      <SosButton lang={lang} contacts={state.contacts} />

      <div className="footer-link">
        <Link to="/family">{t(lang, "familyView")}</Link> · <Link to="/settings">{t(lang, "settings")}</Link>
      </div>
    </main>
  );
}

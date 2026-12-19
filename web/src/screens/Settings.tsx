import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../api";
import { apiBase, isNativeApp, setApiBase } from "../platform";
import { exactAlarmsAllowed, openExactAlarmSettings, scheduleMedicineReminders } from "../reminders";
import { useLang } from "../state";

/** Setup screen for the family member installing the app. Kept in English on purpose. */
export function Settings() {
  const [lang] = useLang();
  const [server, setServer] = useState(apiBase());
  const [check, setCheck] = useState<string>("");
  const [exact, setExact] = useState<boolean | null>(null);
  const [alarms, setAlarms] = useState<string>("");

  useEffect(() => {
    void exactAlarmsAllowed().then(setExact);
  }, []);

  const test = async () => {
    setApiBase(server);
    setCheck("Checking…");
    try {
      const s = await api.state();
      setCheck(`Connected. ${s.elder.name}'s data loaded. Assistant: ${s.mode === "claude" ? "Claude" : "simple mode (no AI key)"}.`);
    } catch {
      setCheck("Could not reach the server. Is it running, and is the phone on the same Wi-Fi?");
    }
  };

  const reschedule = async () => {
    try {
      const s = await api.state();
      const n = await scheduleMedicineReminders(s.medicinesToday, lang);
      setAlarms(isNativeApp() ? `${n} medicine alarms set for the next 7 days.` : "Alarms work only in the Android app.");
    } catch {
      setAlarms("Could not load medicines from the server.");
    }
  };

  return (
    <main className="elder">
      <div className="between" style={{ alignItems: "center" }}>
        <h1 className="display" style={{ margin: 0, fontSize: 28 }}>Setup</h1>
        <Link to="/" className="btn-sm" style={{ display: "flex", alignItems: "center" }}>Done</Link>
      </div>

      <section className="panel">
        <h2>Saathi server</h2>
        <div className="small">
          Emulator: http://10.0.2.2:8787. Real phone: your laptop's Wi-Fi address, for example http://192.168.1.5:8787, or a hosted HTTPS address.
        </div>
        <div className="type-row">
          <input value={server} onChange={(e) => setServer(e.target.value)} placeholder="http://192.168.1.5:8787" aria-label="Server address" inputMode="url" />
        </div>
        <button className="btn btn-green" onClick={test}>Save and test</button>
        {check && <div className="small" style={{ color: "var(--text)" }}>{check}</div>}
      </section>

      <section className="panel">
        <h2>Medicine alarms</h2>
        <div className="small">
          {exact === null
            ? "Alarms are set by the Android app."
            : exact
              ? "Exact alarms are allowed: reminders ring on time."
              : "Exact alarms are off, so Android may ring reminders late. Turn on \"Alarms & reminders\" for Saathi."}
        </div>
        {exact === false && (
          <button className="btn" onClick={async () => { await openExactAlarmSettings(); setExact(await exactAlarmsAllowed()); }}>
            Allow exact alarms
          </button>
        )}
        <button className="btn" onClick={reschedule}>Set alarms now</button>
        {alarms && <div className="small" style={{ color: "var(--text)" }}>{alarms}</div>}
        <div className="small">
          On Xiaomi, Realme, Vivo and Oppo phones also set Saathi's battery use to "No restrictions", or alarms may not ring.
        </div>
      </section>
    </main>
  );
}

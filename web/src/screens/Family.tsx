import { Link } from "react-router-dom";
import { api, dial, type AppState } from "../api";
import { fmtClock, fmtSlot } from "../i18n";
import { useAppState } from "../state";
import { AlertIcon } from "../Icons";

const time = (iso: string) =>
  new Intl.DateTimeFormat("en-IN", { timeZone: "Asia/Kolkata", hour: "numeric", minute: "2-digit", hour12: true }).format(new Date(iso));

const initials = (name: string) =>
  name.replace(/^(Mrs?\.|Dr\.)\s*/, "").split(" ").map((w) => w[0]).join("").slice(0, 2).toUpperCase();

function AlertPanel({ state, onChange }: { state: AppState; onChange: () => void }) {
  const alert = state.alerts.find((a) => a.status === "open");
  if (!alert) return null;
  const first = state.elder.name.split(" ")[0];
  return (
    <section className="alert-block" role="alert">
      <div className="label-green label-amber" style={{ display: "flex", gap: 8, fontWeight: 600, fontSize: 14 }}>
        <AlertIcon size={20} /> Needs attention
      </div>
      <div className="display" style={{ fontSize: 26, lineHeight: 1.15 }}>{first} raised an SOS: {alert.reason}</div>
      <div style={{ fontSize: 15, color: "var(--amber-muted)" }}>Opened at {time(alert.at)}</div>
      <div style={{ display: "flex", flexDirection: "column", gap: 8, marginTop: 4 }}>
        {alert.steps.map((s, i) => (
          <div key={i} className="tl">
            <span className="tl-dot attention" />
            <div><div style={{ fontWeight: 600 }}>{s.text}</div><div className="small">{time(s.at)}</div></div>
          </div>
        ))}
      </div>
      <div className="btn-row">
        <button className="btn-sm green" onClick={() => dial(state.contacts.find((c) => c.role === "neighbour")?.phone ?? "")}>Call neighbour</button>
        <button className="btn-sm" onClick={async () => { await api.resolveAlert(alert.id); onChange(); }}>Mark {first} safe</button>
      </div>
    </section>
  );
}

export function Family() {
  const { state, error, refresh } = useAppState(3000);

  if (!state) return <div className="fam-main">{error ? "Cannot reach the Saathi server." : "Loading…"}</div>;

  const first = state.elder.name.split(" ")[0];
  const doses = state.medicinesToday.flatMap((m) => m.doses.map((d) => ({ m, d })));
  const takenCount = doses.filter((x) => x.d.status === "taken").length;
  const checkin = state.checkins.find((c) => c.date === state.today);
  const openAlert = state.alerts.some((a) => a.status === "open");
  const todayFeed = state.feed.filter((f) => f.at.slice(0, 10) >= state.today.slice(0, 10) || f.severity !== "info").slice(0, 12);
  const lastOrder = state.orders[0];

  return (
    <div className="fam">
      <nav className="fam-nav" aria-label="Main">
        <div className="brand"><span className="brand-dot" />Saathi</div>
        <div className="card" style={{ borderRadius: 16, padding: 14, display: "flex", alignItems: "center", gap: 12 }}>
          <div className="avatar">{initials(state.elder.name)}</div>
          <div><div style={{ fontWeight: 600 }}>{state.elder.name}</div><div className="small">Age {state.elder.age} · {state.elder.area}</div></div>
        </div>
        <div style={{ display: "flex", flexDirection: "column", gap: 4 }}>
          <span className="nav-item on">Today</span>
          <span className="nav-item">Check-ins</span>
          <span className="nav-item">Medicines</span>
          <span className="nav-item">Appointments</span>
          <span className="nav-item">Care circle</span>
        </div>
        <div style={{ marginTop: "auto", borderTop: "1px solid var(--border)", paddingTop: 16 }} className="small">
          Assistant: {state.mode === "claude" ? "Claude" : "simple mode (no AI key)"}<br />
          <Link to="/" style={{ color: "var(--green)" }}>Open {first}'s phone screen →</Link>
        </div>
      </nav>

      <main className="fam-main">
        <div className="between" style={{ flexWrap: "wrap", alignItems: "center" }}>
          <div>
            <h1 className="fam-h1">{first}'s day</h1>
            <div className="small" style={{ fontSize: 15, marginTop: 4 }}>
              {new Intl.DateTimeFormat("en-IN", { timeZone: "Asia/Kolkata", weekday: "long", day: "numeric", month: "long" }).format(new Date(state.now))} · updates every few seconds
            </div>
          </div>
          <div className={`status-pill${openAlert ? " amber" : ""}`}>
            <span className="dot" style={{ background: openAlert ? "var(--amber)" : "var(--green)", width: 10, height: 10, borderRadius: 5 }} />
            {openAlert ? "SOS open" : checkin ? `All well · check-in ${time(checkin.at)}` : "All well"}
          </div>
        </div>

        <AlertPanel state={state} onChange={refresh} />

        <div className="wrap">
          <div className="stat">
            <div className="small">Check-in</div>
            <div className="stat-value" style={{ color: checkin ? "var(--green)" : "var(--text)" }}>{checkin ? "Done" : "Not yet"}</div>
            <div className="small" style={{ marginTop: 4 }}>{checkin ? `Sleep ${checkin.sleep} · pain ${checkin.pain}` : "Saathi asks when she talks"}</div>
          </div>
          <div className="stat">
            <div className="small">Medicines</div>
            <div className="stat-value">{takenCount} of {doses.length} taken</div>
            <div className="small" style={{ marginTop: 4 }}>
              {doses.filter((x) => x.d.status === "due").length > 0 ? `${doses.filter((x) => x.d.status === "due").length} due now` : "Nothing overdue"}
            </div>
          </div>
          <div className="stat">
            <div className="small">Doctor</div>
            <div className="stat-value" style={{ fontSize: 22 }}>{state.appointments[0]?.doctorName ?? "None booked"}</div>
            <div className="small" style={{ marginTop: 4 }}>{state.appointments[0] ? fmtSlot("en", state.appointments[0].time) : "She can book by voice"}</div>
          </div>
          <div className="stat">
            <div className="small">Mood today</div>
            <div className="stat-value" style={{ fontSize: 22 }}>{checkin?.mood ?? "—"}</div>
            <div className="small" style={{ marginTop: 4 }}>{checkin?.notes || "From the daily check-in"}</div>
          </div>
        </div>

        <div className="wrap">
          <section className="panel" style={{ flex: "3 1 380px" }}>
            <h2>Medicines today</h2>
            <div>
              {doses.map(({ m, d }) => (
                <div key={m.id + d.time} className="dose">
                  <div><div style={{ fontWeight: 600 }}>{m.name}</div><div className="small">{fmtClock("en", d.time)} · {m.instructions} · {m.stockDays} days left</div></div>
                  <span className={`chip${d.status === "due" ? " amber" : d.status === "taken" ? "" : " plain"}`}>
                    {d.status === "due" ? "Due" : d.status === "taken" ? "Taken" : d.status === "snoozed" ? "Snoozed" : "Later"}
                  </span>
                </div>
              ))}
            </div>
          </section>
          <section className="panel" style={{ flex: "2 1 300px" }}>
            <h2>Today's timeline</h2>
            {todayFeed.length === 0 && <div className="small">Nothing yet today.</div>}
            {todayFeed.map((f) => (
              <div key={f.id} className="tl">
                <span className={`tl-dot ${f.severity === "info" ? "" : f.severity}`} />
                <div><div style={{ fontWeight: 600 }}>{f.title}</div><div className="small">{time(f.at)} · {f.detail}</div></div>
              </div>
            ))}
          </section>
        </div>

        <div className="wrap">
          <section className="panel" style={{ flex: "1 1 280px" }}>
            <h2>Coming up</h2>
            {state.appointments.length === 0 && !lastOrder && <div className="small">No visits or deliveries.</div>}
            {state.appointments.map((a) => (
              <div key={a.id}><div style={{ fontWeight: 600 }}>{a.doctorName} · {fmtSlot("en", a.time)}</div><div className="small">{a.clinic}</div></div>
            ))}
            {lastOrder && (
              <div><div style={{ fontWeight: 600 }}>Medicines arriving {lastOrder.eta}</div><div className="small">{lastOrder.items.map((i) => `${i.qty} × ${i.name}`).join(", ")} · ₹{lastOrder.total}</div></div>
            )}
          </section>
          <section className="panel" style={{ flex: "1 1 280px" }}>
            <h2>Care circle</h2>
            {state.contacts.map((c, i) => (
              <div key={c.id} style={{ display: "flex", alignItems: "center", gap: 12 }}>
                <div className={`avatar sm${i === 0 ? "" : " plain"}`}>{initials(c.name)}</div>
                <div><div style={{ fontWeight: 600 }}>{c.name}</div><div className="small">{c.relation} · alert order {c.notifyOrder}</div></div>
              </div>
            ))}
          </section>
          <section className="panel card-green" style={{ flex: "1 1 280px" }}>
            <h2 style={{ color: "var(--green)" }}>Waiting for {first}'s yes</h2>
            {state.pending.length === 0 && <div style={{ fontSize: 16, lineHeight: 1.5 }}>Nothing waiting. Saathi never books or orders until {first} says yes.</div>}
            {state.pending.map((p) => <div key={p.id} style={{ fontSize: 16, lineHeight: 1.5 }}>{p.summary}</div>)}
          </section>
        </div>
      </main>
    </div>
  );
}

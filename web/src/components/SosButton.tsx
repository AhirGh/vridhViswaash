import { useRef, useState } from "react";
import { api, dial, type Contact, type Lang } from "../api";
import { t } from "../i18n";
import { ShieldIcon } from "../Icons";

const HOLD_MS = 3000;

/** Hold for 3 seconds to raise SOS. Letting go early cancels. Never depends on the AI. */
export function SosButton({ lang, contacts }: { lang: Lang; contacts: Contact[] }) {
  const [holding, setHolding] = useState(false);
  const [sent, setSent] = useState<null | { name: string; failed: boolean }>(null);
  const timer = useRef<number | undefined>(undefined);

  const first = [...contacts].sort((a, b) => a.notifyOrder - b.notifyOrder)[0];

  const fire = async () => {
    setHolding(false);
    navigator.vibrate?.([200, 100, 200]);
    let failed = false;
    try {
      await api.sos("SOS button held");
    } catch {
      failed = true;
    }
    setSent({ name: first?.name ?? "", failed });
    if (first) dial(first.phone);
  };

  const start = (e: React.PointerEvent) => {
    e.preventDefault();
    if (sent) return;
    navigator.vibrate?.(60);
    setHolding(true);
    timer.current = window.setTimeout(fire, HOLD_MS);
  };
  const stop = () => {
    window.clearTimeout(timer.current);
    setHolding(false);
  };

  return (
    <>
      <button
        className="sos"
        onPointerDown={start}
        onPointerUp={stop}
        onPointerLeave={stop}
        onPointerCancel={stop}
        onContextMenu={(e) => e.preventDefault()}
        aria-label={t(lang, "sosHold")}
      >
        <div className={`sos-fill${holding ? " run" : ""}`} />
        <ShieldIcon size={26} />
        <span>{holding ? t(lang, "sosKeep") : t(lang, "sosHold")}</span>
      </button>

      {sent && (
        <div className="overlay" role="alertdialog" aria-live="assertive">
          <div className="overlay-box">
            <div className="label-green label-amber" style={{ display: "flex", gap: 8, fontWeight: 600 }}>
              <ShieldIcon size={20} /> SOS
            </div>
            <div className="overlay-title">{t(lang, sent.failed ? "sosFailed" : "sosSent", { name: sent.name })}</div>
            {!sent.failed && <div style={{ fontSize: 18, color: "var(--amber-muted)" }}>{t(lang, "sosToldAll")}</div>}
            {first && (
              <button className="btn btn-amber" onClick={() => dial(first.phone)}>
                {t(lang, "call", { name: first.name })}
              </button>
            )}
            <button className="btn" onClick={() => setSent(null)}>
              {t(lang, "close")}
            </button>
          </div>
        </div>
      )}
    </>
  );
}

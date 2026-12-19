import type { Lang, PendingAction } from "../api";
import { fmtSlot, t } from "../i18n";
import { CalendarIcon } from "../Icons";

/** Big yes/no card for a booking or order Saathi has prepared. Nothing happens without her yes. */
export function ConfirmCard({ pending, lang, onYes, onNo, busy }: { pending: PendingAction; lang: Lang; onYes: () => void; onNo: () => void; busy: boolean }) {
  return (
    <div className="confirm" role="group" aria-label={t(lang, "confirmTitle")}>
      <div className="label-green">
        <CalendarIcon size={20} />
        {t(lang, "confirmTitle")}
      </div>
      {pending.kind === "book_appointment" ? (
        <div className="confirm-line">
          <div className="med-title">{pending.payload.doctorName}</div>
          <div>{fmtSlot(lang, pending.payload.slot)}</div>
          <div className="muted">{pending.payload.clinic}</div>
          <div>{t(lang, "fee")}: ₹{pending.payload.fee}</div>
        </div>
      ) : (
        <div className="confirm-line">
          {pending.payload.items.map((i) => (
            <div key={i.name}>
              {i.qty} × {i.name} <span className="muted">({i.pack})</span>
            </div>
          ))}
          <div className="med-title" style={{ marginTop: 6 }}>{t(lang, "total")}: ₹{pending.payload.total}</div>
        </div>
      )}
      <div className="row" style={{ gap: 10 }}>
        <button className="btn btn-green" disabled={busy} onClick={onYes}>{t(lang, "yesDoIt")}</button>
        <button className="btn" disabled={busy} onClick={onNo}>{t(lang, "no")}</button>
      </div>
    </div>
  );
}

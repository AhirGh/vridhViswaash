package app.saathi.server

import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.html.FlowContent
import kotlinx.html.FormMethod
import kotlinx.html.HTML
import kotlinx.html.a
import kotlinx.html.body
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.form
import kotlinx.html.h1
import kotlinx.html.h2
import kotlinx.html.head
import kotlinx.html.lang
import kotlinx.html.link
import kotlinx.html.main
import kotlinx.html.meta
import kotlinx.html.nav
import kotlinx.html.section
import kotlinx.html.span
import kotlinx.html.style
import kotlinx.html.title

private val EN_IN = Locale.forLanguageTag("en-IN")

private fun timeOf(iso: String): String =
    Instant.parse(iso).atZone(IST).format(DateTimeFormatter.ofPattern("h:mm a", EN_IN))

private fun initials(name: String): String =
    name.replace(Regex("^(Mrs?\\.|Dr\\.)\\s*"), "").split(" ").mapNotNull { it.firstOrNull() }.joinToString("").take(2).uppercase()

private fun doseLabel(status: String) = when (status) {
    "due" -> "Due"
    "taken" -> "Taken"
    "snoozed" -> "Snoozed"
    else -> "Later"
}

private fun FlowContent.stat(label: String, value: String, note: String, valueStyle: String = "") {
    div("stat") {
        div("small") { +label }
        div("stat-value") { if (valueStyle.isNotEmpty()) style = valueStyle; +value }
        div("small") { style = "margin-top:4px"; +note }
    }
}

/** The family dashboard: Kotlin version of the React Family screen. Refreshes every 3 seconds. */
fun HTML.familyPage(s: StateView) {
    lang = "en"
    head {
        meta(charset = "utf-8")
        meta(name = "viewport", content = "width=device-width, initial-scale=1")
        meta { attributes["http-equiv"] = "refresh"; attributes["content"] = "3" }
        title("Saathi · Family")
        link(rel = "preconnect", href = "https://fonts.googleapis.com")
        link(rel = "stylesheet", href = "https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600&family=Space+Grotesk:wght@500;700&display=swap")
        link(rel = "stylesheet", href = "/static/theme.css")
    }
    body {
        val first = s.elder.name.substringBefore(' ')
        val doses = s.medicinesToday.flatMap { m -> m.doses.map { d -> m to d } }
        val takenCount = doses.count { it.second.status == "taken" }
        val dueCount = doses.count { it.second.status == "due" }
        val checkin = s.checkins.firstOrNull { it.date == s.today }
        val openAlert = s.alerts.firstOrNull { it.status == "open" }
        val todayFeed = s.feed.filter { it.at.take(10) >= s.today || it.severity != "info" }.take(12)
        val lastOrder = s.orders.firstOrNull()
        val nextAppt = s.appointments.firstOrNull()

        div("fam") {
            nav("fam-nav") {
                div("brand") { span("brand-dot") {}; +"Saathi" }
                div("card") {
                    style = "border-radius:16px;padding:14px;display:flex;align-items:center;gap:12px"
                    div("avatar") { +initials(s.elder.name) }
                    div {
                        div { style = "font-weight:600"; +s.elder.name }
                        div("small") { +"Age ${s.elder.age} · ${s.elder.area}" }
                    }
                }
                div {
                    style = "display:flex;flex-direction:column;gap:4px"
                    a(href = "#today", classes = "nav-item on") { +"Today" }
                    a(href = "#discipline", classes = "nav-item") { +"Medicine discipline" }
                    a(href = "#metrics", classes = "nav-item") { +"Weekly health stats" }
                    a(href = "#history", classes = "nav-item") { +"Saved Rx & history" }
                    a(href = "#care-circle", classes = "nav-item") { +"Care circle" }
                }
                div("small") {
                    style = "margin-top:auto;border-top:1px solid var(--border);padding-top:16px"
                    +"Assistant: ${if (s.mode == "offline") "simple mode (no AI key)" else s.mode}"
                }
            }

            main("fam-main") {
                div("between") {
                    style = "flex-wrap:wrap;align-items:center"
                    div {
                        h1("fam-h1") { +"$first's day" }
                        div("small") {
                            style = "font-size:15px;margin-top:4px"
                            +(Instant.parse(s.now).atZone(IST).format(DateTimeFormatter.ofPattern("EEEE, d MMMM", EN_IN)) + " · updates every few seconds")
                        }
                    }
                    div(if (openAlert != null) "status-pill amber" else "status-pill") {
                        span("dot") {
                            style = "width:10px;height:10px;border-radius:5px;background:" + if (openAlert != null) "var(--amber)" else "var(--green)"
                        }
                        +(if (openAlert != null) "SOS open" else if (checkin != null) "All well · check-in ${timeOf(checkin.at)}" else "All well")
                    }
                }

                if (openAlert != null) {
                    section("alert-block") {
                        attributes["role"] = "alert"
                        div("label-amber") { style = "font-size:14px;font-weight:600"; +"Needs attention" }
                        div("display") { style = "font-size:26px;line-height:1.15"; +"$first raised an SOS: ${openAlert.reason}" }
                        div { style = "font-size:15px;color:var(--amber-muted)"; +"Opened at ${timeOf(openAlert.at)}" }
                        div {
                            style = "display:flex;flex-direction:column;gap:8px;margin-top:4px"
                            for (step in openAlert.steps) {
                                div("tl") {
                                    span("tl-dot attention") {}
                                    div { div { style = "font-weight:600"; +step.text }; div("small") { +timeOf(step.at) } }
                                }
                            }
                        }
                        div("btn-row") {
                            s.contacts.firstOrNull { it.role == "neighbour" }?.let { n ->
                                a(href = "tel:${n.phone}", classes = "btn-sm green") {
                                    style = "display:inline-flex;align-items:center"
                                    +"Call ${n.name}"
                                }
                            }
                            form(action = "/family/alerts/${openAlert.id}/resolve", method = FormMethod.post) {
                                button(classes = "btn-sm") { +"Mark $first safe" }
                            }
                        }
                    }
                }

                div("wrap") {
                    attributes["id"] = "today"
                    stat("Check-in", if (checkin != null) "Done" else "Not yet",
                        if (checkin != null) "Sleep ${checkin.sleep} · pain ${checkin.pain}" else "Saathi asks when she talks",
                        if (checkin != null) "color:var(--green)" else "")
                    stat("Medicines today", "$takenCount of ${doses.size} taken", if (dueCount > 0) "$dueCount due now" else "Nothing overdue")
                    stat("7-day discipline", "${s.medicineDiscipline.adherencePercent}%",
                        "${s.medicineDiscipline.takenDoses}/${s.medicineDiscipline.scheduledDoses} doses · ${s.medicineDiscipline.streakDays}d streak",
                        if (s.medicineDiscipline.adherencePercent >= 80) "color:var(--green)" else "color:var(--amber)")
                    val topMetric = s.weeklyMetrics.firstOrNull()
                    stat("Health metrics (7d)",
                        topMetric?.let { m ->
                            if (m.avgSecondary != null) "${m.avgValue.toInt()}/${m.avgSecondary.toInt()}" else "${m.avgValue}"
                        } ?: "None yet",
                        topMetric?.let { "${it.label} avg (${it.unit}) · ${it.readingCount} logged" } ?: nextAppt?.let { "Dr: ${it.doctorName}" } ?: "Optional manual or report log",
                        "font-size:22px")
                }

                div("wrap") {
                    section("panel") {
                        attributes["id"] = "discipline"
                        style = "flex:3 1 380px"
                        div("between") {
                            style = "align-items:center"
                            h2 { +"Medicine discipline (7-day)" }
                            span("chip" + if (s.medicineDiscipline.adherencePercent >= 80) "" else " amber") { +s.medicineDiscipline.gradeLabel }
                        }
                        div("small") {
                            +"${s.medicineDiscipline.takenDoses} taken · ${s.medicineDiscipline.snoozedDoses} snoozed · ${s.medicineDiscipline.missedDoses} missed · ${s.medicineDiscipline.distinctMedicinesEver} unique medicines tracked"
                        }
                        div("bar-week") {
                            for (day in s.medicineDiscipline.dailyBreakdown) {
                                div("bar-col") {
                                    div("bar-track") {
                                        div("bar-fill" + if (day.scheduled == 0 || day.percent >= 80) "" else " amber") {
                                            style = "height:${day.percent.coerceIn(6, 100)}%"
                                        }
                                    }
                                    div("small") { style = "font-size:12px"; +"${day.percent}%" }
                                    div("small") { style = "font-weight:600;color:var(--text)"; +day.dayLabel }
                                }
                            }
                        }
                        if (s.medicineDiscipline.slotBreakdown.isNotEmpty()) {
                            div("chips") {
                                for (slot in s.medicineDiscipline.slotBreakdown) {
                                    span("chip" + if (slot.percent >= 80) "" else " plain") {
                                        +"${slot.slot}: ${slot.taken}/${slot.scheduled} (${slot.percent}%)"
                                    }
                                }
                            }
                        }
                    }

                    section("panel") {
                        attributes["id"] = "metrics"
                        style = "flex:3 1 380px"
                        h2 { +"Weekly statistical health metrics" }
                        if (s.weeklyMetrics.isEmpty()) {
                            div("small") {
                                +"No health metrics logged in the last 7 days. Blood pressure, blood sugar, heart rate, and checkup report scans are optional and appear here automatically when logged."
                            }
                        } else {
                            div("metric-grid") {
                                for (m in s.weeklyMetrics) {
                                    val latestText = if (m.latestSecondary != null) "${m.latestValue.toInt()}/${m.latestSecondary.toInt()}" else "${m.latestValue}"
                                    val avgText = if (m.avgSecondary != null) "${m.avgValue.toInt()}/${m.avgSecondary.toInt()}" else "${m.avgValue}"
                                    val rangeText = if (m.minSecondary != null && m.maxSecondary != null) {
                                        "${m.minValue.toInt()}–${m.maxValue.toInt()} / ${m.minSecondary.toInt()}–${m.maxSecondary.toInt()}"
                                    } else {
                                        "${m.minValue} – ${m.maxValue}"
                                    }
                                    val deltaText = m.deltaFromLastWeek?.let { d ->
                                        val sign = if (d > 0) "+" else ""
                                        "$sign$d vs prior 7d"
                                    } ?: "First logged week"

                                    div("metric-card") {
                                        div("between") {
                                            div { style = "font-weight:600"; +"${m.label} (${m.unit})" }
                                            span("chip plain") { +"n=${m.readingCount}" }
                                        }
                                        div("stat-value") { style = "font-size:24px;margin-top:4px"; +"Avg $avgText" }
                                        div("small") { +"Latest: $latestText (${m.latestDate}) · Range: $rangeText" }
                                        div("small") { +"Trend: $deltaText" }
                                        val maxAxis = m.points.mapNotNull { it.avgValue }.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
                                        div("bar-week compact") {
                                            for (pt in m.points) {
                                                val h = pt.avgValue?.let { ((it / maxAxis) * 100.0).toInt().coerceIn(12, 100) } ?: 6
                                                div("bar-col") {
                                                    div("bar-track compact") {
                                                        div("bar-fill" + if (pt.count == 0) " empty" else "") {
                                                            style = "height:${h}%"
                                                        }
                                                    }
                                                    div("small") { style = "font-size:11px"; +pt.dayLabel }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                div("wrap") {
                    section("panel") {
                        attributes["id"] = "history"
                        style = "flex:3 1 380px"
                        h2 { +"Medicine history & saved forms (${s.medicineHistory.size} tracked)" }
                        div("small") { +"Every medicine taken or saved via form/AI scan is kept across reinstalls for fast reuse." }
                        if (s.medicineHistory.isEmpty()) {
                            div("small") { +"No recorded medicines yet." }
                        } else {
                            for (h in s.medicineHistory.take(12)) {
                                div("dose") {
                                    div {
                                        div { style = "font-weight:600"; +"${h.name} ${h.dose}".trim() }
                                        div("small") {
                                            +"${h.lastTimes.ifEmpty { listOf("as needed") }.joinToString(", ")} · Taken ${h.totalDosesTaken}x · Forms ${h.prescriptionCount}x"
                                        }
                                    }
                                    span("chip plain") { +h.source.uppercase() }
                                }
                            }
                        }
                        if (s.prescriptions.isNotEmpty()) {
                            div("small") { style = "margin-top:8px;font-weight:600;color:var(--text)"; +"Recent saved prescriptions (${s.prescriptions.size})" }
                            for (rx in s.prescriptions.take(5)) {
                                val title = rx.title.ifBlank { rx.doctor.ifBlank { "Saved prescription" } }
                                div("small") {
                                    +"• $title (${rx.medicines.size} meds · ${rx.overallConfidence.uppercase()} ${rx.confidenceScore}%)"
                                }
                            }
                        }
                    }
                }

                div("wrap") {
                    section("panel") {
                        style = "flex:3 1 380px"
                        h2 { +"Medicines today" }
                        div {
                            for ((m, d) in doses) {
                                div("dose") {
                                    div {
                                        div { style = "font-weight:600"; +m.name }
                                        div("small") { +"${formatClock(d.time)} · ${m.instructions} · ${m.stockDays} days left" }
                                    }
                                    span("chip" + when (d.status) { "due" -> " amber"; "taken" -> ""; else -> " plain" }) { +doseLabel(d.status) }
                                }
                            }
                        }
                    }
                    section("panel") {
                        style = "flex:2 1 300px"
                        h2 { +"Today's timeline" }
                        if (todayFeed.isEmpty()) div("small") { +"Nothing yet today." }
                        for (f in todayFeed) {
                            div("tl") {
                                span("tl-dot" + if (f.severity == "info") "" else " ${f.severity}") {}
                                div { div { style = "font-weight:600"; +f.title }; div("small") { +"${timeOf(f.at)} · ${f.detail}" } }
                            }
                        }
                    }
                }

                div("wrap") {
                    section("panel") {
                        style = "flex:1 1 280px"
                        h2 { +"Coming up" }
                        if (s.appointments.isEmpty() && lastOrder == null) div("small") { +"No visits or deliveries." }
                        for (a in s.appointments) {
                            div { div { style = "font-weight:600"; +"${a.doctorName} · ${formatSlot(a.time)}" }; div("small") { +a.clinic } }
                        }
                        if (lastOrder != null) {
                            div {
                                div { style = "font-weight:600"; +"Medicines arriving ${lastOrder.eta}" }
                                div("small") { +(lastOrder.items.joinToString(", ") { "${it.qty} × ${it.name}" } + " · ₹${lastOrder.total}") }
                            }
                        }
                    }
                    section("panel") {
                        attributes["id"] = "care-circle"
                        style = "flex:1 1 280px"
                        h2 { +"Care circle" }
                        for ((i, c) in s.contacts.withIndex()) {
                            div {
                                style = "display:flex;align-items:center;gap:12px"
                                div("avatar sm" + if (i == 0) "" else " plain") { +initials(c.name) }
                                div { div { style = "font-weight:600"; +c.name }; div("small") { +"${c.relation} · alert order ${c.notifyOrder}" } }
                            }
                        }
                    }
                    section("panel card-green") {
                        style = "flex:1 1 280px"
                        h2 { style = "color:var(--green)"; +"Waiting for $first's yes" }
                        if (s.pending.isEmpty()) div { style = "font-size:16px;line-height:1.5"; +"Nothing waiting. Saathi never books or orders until $first says yes." }
                        for (p in s.pending) div { style = "font-size:16px;line-height:1.5"; +p.summary }
                    }
                }
            }
        }
    }
}


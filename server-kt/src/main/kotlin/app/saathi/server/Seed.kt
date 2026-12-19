package app.saathi.server

import java.time.Instant

/** Demo data taken from the team's UI mockups. Phone numbers are fake. */
fun seedDb(now: Instant): Db {
    fun slotsFor(times: List<String>): MutableList<String> {
        val out = mutableListOf<String>()
        for (day in 1..4) {
            val key = addDaysKey(now, day)
            for (t in times) out += fromIst(key, t).toString()
        }
        return out
    }

    return Db(
        elder = Elder("elder_kamala", "Kamala Roy", 72, Lang.BN, "Salt Lake", "Kolkata"),
        pharmacy = "Salt Lake Medicals (demo)",
        settings = UserSettings(language = Lang.BN, updatedAt = now.toString()),
        contacts = mutableListOf(
            Contact("c_arjun", "Arjun", "son", "+910000000001", "family", 1),
            Contact("c_das", "Mrs. Das", "neighbour", "+910000000002", "neighbour", 2),
            Contact("c_rahul", "Rahul", "care responder", "+910000000003", "responder", 3),
        ),
        doctors = mutableListOf(
            Doctor("d_sen", "Dr. Sen", "General physician", "Sen Family Clinic", "Salt Lake", 500, slotsFor(listOf("10:30", "17:00"))),
            Doctor("d_mukherjee", "Dr. Mukherjee", "Orthopaedic (bones and joints, knee pain)", "City Ortho Centre", "Bidhannagar", 800, slotsFor(listOf("11:00", "18:30"))),
            Doctor("d_banerjee", "Dr. Banerjee", "Cardiologist (heart, blood pressure)", "Heart Care Kolkata", "Ultadanga", 1000, slotsFor(listOf("09:30", "16:00"))),
            Doctor("d_ghosh", "Dr. Ghosh", "Eye specialist", "Clear Vision Eye Clinic", "Salt Lake", 600, slotsFor(listOf("12:00"))),
        ),
        appointments = mutableListOf(),
        medicines = mutableListOf(
            Medicine("m_amlo", "Amlodipine 5 mg", "blood pressure", "1 tablet", listOf("08:00"), "after breakfast", 4, "p_amlo"),
            Medicine("m_metf", "Metformin 500 mg", "sugar (diabetes)", "1 tablet", listOf("08:00", "20:00"), "after food", 20, "p_metf"),
            Medicine("m_calc", "Calcium + Vitamin D3", "bones", "1 tablet", listOf("13:00"), "after lunch", 12, "p_calc"),
            Medicine("m_ator", "Atorvastatin 10 mg", "cholesterol", "1 tablet", listOf("20:00"), "after dinner", 9, "p_ator"),
        ),
        doseLogs = mutableListOf(),
        products = mutableListOf(
            Product("p_amlo", "Amlodipine 5 mg", "strip of 15 tablets", 45),
            Product("p_metf", "Metformin 500 mg", "strip of 15 tablets", 30),
            Product("p_calc", "Calcium + Vitamin D3", "strip of 15 tablets", 110),
            Product("p_ator", "Atorvastatin 10 mg", "strip of 10 tablets", 95),
            Product("p_para", "Paracetamol 500 mg", "strip of 15 tablets", 20),
            Product("p_gel", "Diclofenac pain relief gel", "30 g tube", 120),
            Product("p_ors", "ORS powder", "pack of 5 sachets", 60),
            Product("p_bpm", "Digital BP monitor", "1 device", 1800),
        ),
        orders = mutableListOf(),
        pendingActions = mutableListOf(),
        checkins = mutableListOf(),
        feed = mutableListOf(
            FeedEvent("f_setup", now.toString(), "system", "Saathi is set up for Kamala", "Medicines, doctors and the care circle are ready.", "info"),
        ),
        alerts = mutableListOf(),
    ).also { seeded ->
        seeded.medicines.forEach { m ->
            recordMedicineUsage(
                db = seeded,
                name = m.name,
                dose = m.dose,
                times = m.times,
                instructions = m.instructions,
                durationDays = m.stockDays,
                source = "seed",
                nowIso = now.toString(),
                incrementPrescription = true,
            )
        }
    }
}

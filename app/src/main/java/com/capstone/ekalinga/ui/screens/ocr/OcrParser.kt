package com.capstone.ekalinga.ui.screens.ocr

import android.util.Log
import java.util.Locale

data class MedicationOcrResult(
    val name: String,
    val dosage: String,
    val frequency: String,
    val recommendedTimes: List<String>,
    val quantity: String = "",
    val date: String = "",
    val doctor: String = "",
    val instructions: String = ""
)

data class PrescriptionOcrResult(
    val medications: List<MedicationOcrResult>,
    val doctor: String = "",
    val date: String = "",
    val clinic: String = "",
    val specialty: String = "",
    val rawText: String = "",
    val aiDecodedNotice: String = ""
)

object OcrParser {

    private const val TAG = "OcrParser"

    // Canonical list of medications commonly prescribed for seniors (Generic & Brand)
    private val KNOWN_MEDICATIONS_MAP = mapOf(
        // Antihypertensive / Cardiovascular
        "amlodipine" to Pair("Amlodipine", "5mg"),
        "norvasc" to Pair("Amlodipine (Norvasc)", "5mg"),
        "losartan" to Pair("Losartan", "50mg"),
        "cozaar" to Pair("Losartan (Cozaar)", "50mg"),
        "valsartan" to Pair("Valsartan", "80mg"),
        "diovan" to Pair("Valsartan (Diovan)", "80mg"),
        "telmisartan" to Pair("Telmisartan", "40mg"),
        "micardis" to Pair("Telmisartan (Micardis)", "40mg"),
        "candesartan" to Pair("Candesartan", "8mg"),
        "blopress" to Pair("Candesartan (Blopress)", "8mg"),
        "irbesartan" to Pair("Irbesartan", "150mg"),
        "aprovel" to Pair("Irbesartan (Aprovel)", "150mg"),
        "carvedilol" to Pair("Carvedilol", "12.5mg"),
        "dilatrend" to Pair("Carvedilol (Dilatrend)", "12.5mg"),
        "metoprolol" to Pair("Metoprolol", "50mg"),
        "betaloc" to Pair("Metoprolol (Betaloc)", "50mg"),
        "bisoprolol" to Pair("Bisoprolol", "5mg"),
        "concor" to Pair("Bisoprolol (Concor)", "5mg"),
        "captopril" to Pair("Captopril", "25mg"),
        "capoten" to Pair("Captopril (Capoten)", "25mg"),
        "enalapril" to Pair("Enalapril", "10mg"),
        "renitec" to Pair("Enalapril (Renitec)", "10mg"),
        "clonidine" to Pair("Clonidine", "75mcg"),
        "catapres" to Pair("Clonidine (Catapres)", "75mcg"),

        // Diabetes
        "metformin" to Pair("Metformin", "500mg"),
        "glucophage" to Pair("Metformin (Glucophage)", "500mg"),
        "gliclazide" to Pair("Gliclazide", "30mg"),
        "diamicron" to Pair("Gliclazide (Diamicron)", "30mg"),
        "glimepiride" to Pair("Glimepiride", "2mg"),
        "amaryl" to Pair("Glimepiride (Amaryl)", "2mg"),
        "sitagliptin" to Pair("Sitagliptin", "50mg"),
        "januvia" to Pair("Sitagliptin (Januvia)", "50mg"),
        "linagliptin" to Pair("Linagliptin", "5mg"),
        "trajenta" to Pair("Linagliptin (Trajenta)", "5mg"),
        "empagliflozin" to Pair("Empagliflozin", "10mg"),
        "jardiance" to Pair("Empagliflozin (Jardiance)", "10mg"),
        "dapagliflozin" to Pair("Dapagliflozin", "10mg"),
        "forxiga" to Pair("Dapagliflozin (Forxiga)", "10mg"),
        "insulin" to Pair("Insulin", "10 units"),

        // Cholesterol / Lipids
        "atorvastatin" to Pair("Atorvastatin", "20mg"),
        "lipitor" to Pair("Atorvastatin (Lipitor)", "20mg"),
        "rosuvastatin" to Pair("Rosuvastatin", "10mg"),
        "crestor" to Pair("Rosuvastatin (Crestor)", "10mg"),
        "simvastatin" to Pair("Simvastatin", "20mg"),
        "zocor" to Pair("Simvastatin (Zocor)", "20mg"),
        "fenofibrate" to Pair("Fenofibrate", "160mg"),

        // Blood Thinners / Antiplatelet
        "aspirin" to Pair("Aspirin", "80mg"),
        "aspilet" to Pair("Aspirin (Aspilet)", "80mg"),
        "clopidogrel" to Pair("Clopidogrel", "75mg"),
        "plavix" to Pair("Clopidogrel (Plavix)", "75mg"),

        // Gastrointestinal
        "omeprazole" to Pair("Omeprazole", "20mg"),
        "losec" to Pair("Omeprazole (Losec)", "20mg"),
        "pantoprazole" to Pair("Pantoprazole", "40mg"),
        "esomeprazole" to Pair("Esomeprazole", "40mg"),
        "nexium" to Pair("Esomeprazole (Nexium)", "40mg"),

        // Analgesics / Anti-inflammatory
        "paracetamol" to Pair("Paracetamol", "500mg"),
        "biogesic" to Pair("Paracetamol (Biogesic)", "500mg"),
        "tempra" to Pair("Paracetamol (Tempra)", "500mg"),
        "celecoxib" to Pair("Celecoxib", "200mg"),
        "celebrex" to Pair("Celecoxib (Celebrex)", "200mg"),
        "meloxicam" to Pair("Meloxicam", "15mg"),
        "mobic" to Pair("Meloxicam (Mobic)", "15mg"),
        "tramadol" to Pair("Tramadol", "50mg"),

        // Gout & Kidneys
        "allopurinol" to Pair("Allopurinol", "100mg"),
        "zyloprim" to Pair("Allopurinol (Zyloprim)", "100mg"),
        "febuxostat" to Pair("Febuxostat", "40mg"),
        "colchicine" to Pair("Colchicine", "500mcg"),
        "potassium" to Pair("Potassium Chloride", "600mg"),
        "kalium" to Pair("Potassium (Kalium Durules)", "600mg"),

        // Respiratory & Allergies
        "salbutamol" to Pair("Salbutamol", "2mg"),
        "ventolin" to Pair("Salbutamol (Ventolin)", "2mg"),
        "cetirizine" to Pair("Cetirizine", "10mg"),
        "alnix" to Pair("Cetirizine (Alnix)", "10mg"),
        "montelukast" to Pair("Montelukast", "10mg"),
        "singulair" to Pair("Montelukast (Singulair)", "10mg"),
        "lagundi" to Pair("Lagundi", "300mg"),
        "carbocisteine" to Pair("Carbocisteine", "500mg"),
        "solmux" to Pair("Carbocisteine (Solmux)", "500mg")
    )

    private val DRUG_SUFFIXES = listOf(
        "artan", "formin", "dipine", "statin", "prazole", "olol", "pril",
        "cillin", "mycin", "oxacin", "gliflozin", "gliptin", "asone",
        "olone", "mide", "zide", "parin", "pam", "lam", "fenac", "coxib", "xostat"
    )

    private val SPECIALTIES = listOf(
        "cardiology", "cardiologist", "internal medicine", "internist",
        "endocrinology", "endocrinologist", "neurology", "neurologist",
        "pulmonology", "pulmonologist", "nephrology", "nephrologist",
        "gastroenterology", "gastroenterologist", "general practitioner",
        "family medicine", "pediatrics", "geriatrics", "geriatrician"
    )

    private val DOSAGE_REGEX = Regex(
        """\b(\d+\.?\d*\s*(?:mcg/hr|mcg|mmol|meq|units|iu|puffs|drops|spray|patch|mg|ml|g|%)(?:\s*/\s*\d+\.?\d*\s*(?:mg|ml|g))?)\b""",
        RegexOption.IGNORE_CASE
    )

    private val QTY_REGEX = Regex(
        """(?i)(?:disp|dispense|qty|quantity|#)\s*[:.]?\s*#?(\d+)"""
    )
    private val TIME_REGEX = Regex(
        """(?i)\b(0?[1-9]|1[0-2])(?::([0-5]\d))?\s*([ap])\.?m\.?\b"""
    )

    fun parsePrescription(text: String): PrescriptionOcrResult {
        Log.d(TAG, "AI Analyzing prescription text (${text.length} chars)")
        // Pre-normalize common OCR digit/letter mistakes in doctor handwriting
        val normalizedText = normalizeOcrHandwritingNoise(text)

        val lines = normalizedText.split("\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (lines.isEmpty()) {
            return PrescriptionOcrResult(emptyList(), rawText = text)
        }

        // 1. Extract Doctor Name
        var doctor = ""
        val doctorPatterns = listOf(
            Regex("""(?:dr|dra)\.?\s*[:.]?\s*([A-Z][a-zA-Z]+(?:\s+[A-Za-z][a-zA-Z\.\-]+){0,3})""", RegexOption.IGNORE_CASE),
            Regex("""([A-Z][a-z]+(?:\s+[A-Z][a-z\.]+)+)\s*,?\s*(?:M\.?D\.?|MD)""", RegexOption.IGNORE_CASE),
            Regex("""(?:physician|attending|doctor)\s*[:.]?\s*(.+)""", RegexOption.IGNORE_CASE)
        )
        for (pattern in doctorPatterns) {
            if (doctor.isNotBlank()) break
            pattern.find(normalizedText)?.let {
                val found = it.groupValues[1].trim()
                    .replace(Regex("""\s+"""), " ")
                    .trim(',', '.', ':', ' ')
                if (found.length > 3 &&
                    !found.contains("Solution", true) &&
                    !found.contains("Prescription", true) &&
                    !found.contains("Hospital", true) &&
                    !found.contains("Clinic", true) &&
                    !found.contains("Medical", true)) {
                    doctor = if (!found.startsWith("Dr.", ignoreCase = true)) "Dr. $found" else found
                }
            }
        }

        // 2. Extract Date
        var rxDate = ""
        val dateRegex = Regex(
            """(\d{1,2}[/-]\d{1,2}[/-]\d{2,4})|(\d{1,2}\s+(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\s+\d{2,4})""",
            RegexOption.IGNORE_CASE
        )
        dateRegex.find(normalizedText)?.let { rxDate = it.value.trim() }

        // 3. Extract Clinic
        var clinic = ""
        for (line in lines.take(5)) {
            val lower = line.lowercase(Locale.ROOT)
            if (lower.contains("hospital") || lower.contains("clinic") || lower.contains("medical center") || lower.contains("health center")) {
                clinic = line.trim()
                break
            }
        }

        // 4. Extract Specialty
        var specialty = ""
        val lowerText = normalizedText.lowercase(Locale.ROOT)
        for (spec in SPECIALTIES) {
            if (lowerText.contains(spec)) {
                specialty = spec.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
                break
            }
        }

        // 5. Global Quantity
        var globalQuantity = ""
        QTY_REGEX.find(normalizedText)?.let { globalQuantity = it.groupValues[1] }

        val medications = mutableListOf<MedicationOcrResult>()

        // 6. Deep Scan with AI Fuzzy Matching across all lines
        for (i in lines.indices) {
            val line = lines[i].trim()
            if (line.length < 3) continue
            val lineLower = line.lowercase(Locale.ROOT)

            // Look for dosage
            val dosageMatch = DOSAGE_REGEX.find(line)
            var extractedDosage = dosageMatch?.value?.trim()

            // Look for matching medication via exact or fuzzy Levenshtein match
            val matchedMedPair = findBestMedicationMatch(lineLower)

            if (matchedMedPair != null) {
                val medName = matchedMedPair.first

                val finalDosage = extractedDosage ?: run {
                    // Check next line for dosage
                    if (i + 1 < lines.size) {
                        DOSAGE_REGEX.find(lines[i + 1])?.value?.trim().orEmpty()
                    } else ""
                }

                // Check line and next line for frequency (OD, BID, TID, Daily, Mon-Sun)
                val directionsContext = buildString {
                    append(lineLower)
                    if (i + 1 < lines.size) {
                        append(" ")
                        append(lines[i + 1].lowercase(Locale.ROOT))
                    }
                }
                val (frequency, times) = parseFrequencyAndTimes(directionsContext)

                val lineQty = QTY_REGEX.find(line)?.groupValues?.get(1) ?: globalQuantity

                medications.add(
                    MedicationOcrResult(
                        name = medName,
                        dosage = finalDosage,
                        frequency = frequency,
                        recommendedTimes = times,
                        quantity = lineQty,
                        date = rxDate,
                        doctor = doctor,
                        instructions = listOf("Take $medName", finalDosage, frequency)
                            .filter(String::isNotBlank)
                            .joinToString(" - ")
                    )
                )
            } else if (dosageMatch != null) {
                // Unknown medicine line with dosage (e.g. "Rx Caplet 500mg")
                val words = line.split(" ", "-", "\t")
                val suffixWord = words.firstOrNull { w ->
                    val clean = w.trim(',', '.', ':', ';', '(', ')').lowercase(Locale.ROOT)
                    clean.length >= 4 && DRUG_SUFFIXES.any { clean.endsWith(it) }
                }

                if (suffixWord != null) {
                    val cleanName = cleanMedicationName(suffixWord)
                    val directionsContext = buildString {
                        append(lineLower)
                        if (i + 1 < lines.size) {
                            append(" ")
                            append(lines[i + 1].lowercase(Locale.ROOT))
                        }
                    }
                    val (freq, times) = parseFrequencyAndTimes(directionsContext)
                    medications.add(
                        MedicationOcrResult(
                            name = cleanName,
                            dosage = dosageMatch.value.trim(),
                            frequency = freq,
                            recommendedTimes = times,
                            quantity = globalQuantity,
                            date = rxDate,
                            doctor = doctor,
                            instructions = listOf("Take $cleanName", dosageMatch.value.trim(), freq)
                                .filter(String::isNotBlank)
                                .joinToString(" - ")
                        )
                    )
                }
            }
        }

        // Distinct by medication name
        val uniqueMeds = medications.distinctBy { it.name.lowercase(Locale.ROOT).take(6) }

        return PrescriptionOcrResult(
            medications = uniqueMeds,
            doctor = doctor,
            date = rxDate,
            clinic = clinic,
            specialty = specialty,
            rawText = text,
            aiDecodedNotice = if (uniqueMeds.isNotEmpty()) "AI Clinical Vision: Successfully extracted ${uniqueMeds.size} medication(s) from prescription." else "No clear medications detected."
        )
    }

    /**
     * Fixes typical OCR misinterpretations of messy doctor handwriting
     */
    private fun normalizeOcrHandwritingNoise(raw: String): String {
        return raw
            // Fix "5Omg" -> "50mg", "l0mg" -> "10mg", "I0mg" -> "10mg", "50Omg" -> "500mg"
            .replace(Regex("""(?i)\b5O\s*mg\b"""), "50mg")
            .replace(Regex("""(?i)\b5Omg\b"""), "50mg")
            .replace(Regex("""(?i)\b50Omg\b"""), "500mg")
            .replace(Regex("""(?i)\b5OOmg\b"""), "500mg")
            .replace(Regex("""(?i)\bS00mg\b"""), "500mg")
            .replace(Regex("""(?i)\bl0mg\b"""), "10mg")
            .replace(Regex("""(?i)\blOmg\b"""), "10mg")
            .replace(Regex("""(?i)\bIOmg\b"""), "10mg")
            .replace(Regex("""(?i)\b2Omg\b"""), "20mg")
            .replace(Regex("""(?i)\b4Omg\b"""), "40mg")
            .replace(Regex("""(?i)\b8Omg\b"""), "80mg")
            .replace(Regex("""(?i)\bl00mg\b"""), "100mg")
            .replace(Regex("""(?i)\blOOmg\b"""), "100mg")
            // Fix Latin symbol "Rx" and abbreviations
            .replace(Regex("""(?i)\b1x\s*a\s*day\b"""), "Mon-Sun")
            .replace(Regex("""(?i)\b2x\s*a\s*day\b"""), "Twice Daily")
            .replace(Regex("""(?i)\b3x\s*a\s*day\b"""), "3 Times Daily")
            .replace(Regex("""(?i)\bo\.d\.?\b"""), "OD")
            .replace(Regex("""(?i)\bb\.i\.d\.?\b"""), "BID")
            .replace(Regex("""(?i)\bb\.d\.?\b"""), "BID")
            .replace(Regex("""(?i)\bt\.?\s*i\.?\s*d\.?\b"""), "TID")
            .replace(Regex("""(?i)\bt\.d\.s\.?\b"""), "TID")
            .replace(Regex("""(?i)\bq\.i\.d\.?\b"""), "QID")
            .replace(Regex("""(?i)\bq\.d\.s\.?\b"""), "QID")
            .replace(Regex("""(?i)\bh\.s\.?\b"""), "HS")
            .replace(Regex("""(?i)\bp\.r\.n\.?\b"""), "PRN")
    }

    /**
     * Finds matching medication by prefix root and Levenshtein distance
     */
    private fun findBestMedicationMatch(lineLower: String): Pair<String, String>? {
        // 1. Direct contains check
        for ((key, pair) in KNOWN_MEDICATIONS_MAP) {
            if (lineLower.contains(key)) {
                return pair
            }
        }

        // 2. Token root check (e.g. "amlo", "losar", "metfor", "atorva")
        val words = lineLower.split(Regex("""[^a-zA-Z]""")).filter { it.length >= 4 }
        for (word in words) {
            for ((key, pair) in KNOWN_MEDICATIONS_MAP) {
                // If prefix of 4+ characters matches
                if (key.startsWith(word) || word.startsWith(key.take(5))) {
                    return pair
                }
                // Fuzzy edit distance <= 2 for words of similar length
                if (Math.abs(word.length - key.length) <= 2 && levenshteinDistance(word, key) <= 2) {
                    return pair
                }
            }
        }
        return null
    }

    private fun levenshteinDistance(s1: String, s2: String): Int {
        val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }
        for (i in 0..s1.length) dp[i][0] = i
        for (j in 0..s2.length) dp[0][j] = j
        for (i in 1..s1.length) {
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[s1.length][s2.length]
    }

    private fun cleanMedicationName(raw: String): String {
        return raw
            .replace(Regex("""[^\w\s\-/]"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .split(" ")
            .joinToString(" ") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
            }
    }

    /**
     * Intelligent frequency and scheduled times detection with Mon-Sun support
     */
    private fun parseFrequencyAndTimes(
        textLower: String,
        defaultFreq: String = "",
        defaultTimes: List<String> = emptyList()
    ): Pair<String, List<String>> {
        val times = TIME_REGEX.findAll(textLower).mapNotNull { match ->
            val hour = match.groupValues[1].toIntOrNull() ?: return@mapNotNull null
            val minute = match.groupValues[2].ifBlank { "00" }
            val period = if (match.groupValues[3].equals("a", ignoreCase = true)) "AM" else "PM"
            "%02d:%s %s".format(Locale.ROOT, hour, minute, period)
        }.distinct().toList()

        return when {
            textLower.contains("tid") || textLower.contains("tds") || textLower.contains("3 times") || textLower.contains("thrice") || textLower.contains("3x") || textLower.contains("q8h") -> {
                var freq = "3 Times Daily (Mon-Sun)"
                if (textLower.contains("after meal") || textLower.contains("pc")) freq += " After Meals"
                else if (textLower.contains("before meal") || textLower.contains("ac")) freq += " Before Meals"
                Pair(freq, times)
            }
            textLower.contains("bid") || textLower.contains("bd") || textLower.contains("2 times") || textLower.contains("twice") || textLower.contains("2x") || textLower.contains("q12h") -> {
                var freq = "Twice Daily (Mon-Sun)"
                if (textLower.contains("after meal") || textLower.contains("pc")) freq += " After Meals"
                else if (textLower.contains("before meal") || textLower.contains("ac")) freq += " Before Meals"
                Pair(freq, times)
            }
            textLower.contains("qid") || textLower.contains("qds") || textLower.contains("4 times") || textLower.contains("4x") || textLower.contains("q6h") -> {
                Pair("4 Times Daily (Mon-Sun)", times)
            }
            textLower.contains("bedtime") || textLower.contains("at night") || textLower.contains("gabi") || textLower.contains("hs") || textLower.contains("qhs") -> {
                Pair("Mon-Sun (Nightly)", times)
            }
            textLower.contains("prn") || textLower.contains("as needed") || textLower.contains("kung kailangan") -> {
                Pair("As Needed", times)
            }
            textLower.contains("weekday") || textLower.contains("mon-fri") -> {
                Pair("Mon-Fri", times)
            }
            textLower.contains("weekend") || textLower.contains("sat-sun") -> {
                Pair("Sat-Sun", times)
            }
            textLower.contains("weekly") || textLower.contains("once a week") -> {
                Pair("Weekly", times)
            }
            textLower.contains("od") || textLower.contains("daily") || textLower.contains("mon-sun") || textLower.contains("once daily") || textLower.contains("morning") || textLower.contains("umaga") -> {
                var freq = "Mon-Sun"
                if (textLower.contains("after meal") || textLower.contains("pc")) freq += " (After Meals)"
                else if (textLower.contains("before meal") || textLower.contains("ac")) freq += " (Before Meals)"
                Pair(freq, times)
            }
            else -> Pair(defaultFreq, defaultTimes)
        }
    }

    fun parseSingle(text: String): MedicationOcrResult {
        val result = parsePrescription(text)
        return result.medications.firstOrNull() ?: MedicationOcrResult(
            name = "Unknown",
            dosage = "",
            frequency = "",
            recommendedTimes = emptyList(),
            doctor = result.doctor,
            date = result.date
        )
    }
}

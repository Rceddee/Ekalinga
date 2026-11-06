package com.capstone.ekalinga.data.repository

import java.util.Locale

/**
 * World-class geriatric clinical knowledge & triage engine for E-KALINGA.
 * Analyzes health queries to detect critical medical emergencies, provide structured geriatric advice,
 * and serve as a reliable, empathetic clinical companion in Filipino, English, and Taglish.
 */
object ClinicalKnowledgeEngine {

    data class TriageResult(
        val responseText: String,
        val isEmergency: Boolean = false
    )

    private val EMERGENCY_KEYWORDS = listOf(
        "chest pain", "chest tightness", "heart attack", "can't breathe",
        "cannot breathe", "shortness of breath", "difficulty breathing",
        "sudden numbness", "face drooping", "arm weakness", "slurred speech",
        "stroke", "fainted", "unconscious", "passed out", "seizure",
        "coughing blood", "vomiting blood", "severe bleeding", "overdose",
        "paninikip ng dibdib", "hirap huminga", "hindi makahinga", "hinimatay",
        "nawalan ng malay", "inatake sa puso", "nangingisay", "sumusuka ng dugo",
        "di makahinga", "masakit ang dibdib", "naninikip ang dibdib"
    )

    fun evaluate(query: String, healthContext: String? = null): TriageResult {
        val q = query.lowercase(Locale.ROOT).trim()
        val isMissedDoseQuestion = listOf("missed", "nakalimutan", "nalimutan", "skip", "nakaligtaan")
            .any(q::contains)

        // 0. EMERGENCY DETECTION (TOP PRIORITY)
        if (EMERGENCY_KEYWORDS.any { q.contains(it) }) {
            return TriageResult(
                responseText = "🚨 **URGENT MEDICAL ATTENTION RECOMMENDED / AGARANG TULONG MEDIKAL**\n\n" +
                        "Ang inyong mga nabanggit na sintomas ay maaaring senyales ng isang **seryosong medikal na emergency**.\n\n" +
                        "• **Agarang Aksyon**: Pindutin agad ang pulang **SOS button** sa E-KALINGA upang maalerto ang inyong pamilya at maibahagi ang inyong lokasyon.\n" +
                        "• **Tumawag sa Hotline**: Tumawag sa 911 o sa pinakamalapit na Emergency Room / Barangay Health Center.\n" +
                        "• **Kaligtasan**: Maupo o humiga sa ligtas at komportableng posisyon. Huwag maglakad o magmaneho nang mag-isa.\n\n" +
                        "*(Paalala ng E-KALINGA: Ang AI ay gabay lamang at hindi kapalit ng agarang tulong ng ospital at doktor.)*",
                isEmergency = true
            )
        }

        // 1. GREETINGS & APP IDENTITY
        if (q == "hi" || q == "hello" || q == "hey" || q.contains("good morning") || q.contains("good afternoon") ||
            q.contains("good evening") || q == "kamusta" || q == "kumusta" || q == "magandang araw" ||
            q == "magandang umaga" || q == "magandang hapon" || q == "magandang gabi") {
            return TriageResult(
                responseText = "Magandang araw po! Ako ang inyong **E-KALINGA Chatbot**.\n\n" +
                        "Narito po ako upang alalayan kayo sa inyong kalusugan bilang senior citizen. Maaari ninyo akong tanungin ukol sa:\n" +
                        "• **Inyong mga Gamot**: Oras ng pag-inom, tamang dosis, at paalala kung may nakaligtaan\n" +
                        "• **Sintomas at Pakiramdam**: High blood, diabetes, pananakit ng kasukasuan, ubo, lagnat, o pagkahilo\n" +
                        "• **Masustansyang Pagkain at Pamumuhay**: Bawas-asin, ehersisyo, at kaligtasan sa bahay\n\n" +
                        "Kamusta po ang inyong pakiramdam ngayon? May nararamdaman po ba kayo?"
            )
        }

        // 2. USER'S PERSONAL HEALTH RECORDS & MEDS INQUIRY
        if ((q.contains("gamot ko") || q.contains("mga gamot") || q.contains("my meds") ||
            q.contains("my medication") || q.contains("what medications") || q.contains("iniinom ko") || q.contains("maintenance")) &&
            !healthContext.isNullOrBlank()) {
            return TriageResult(
                responseText = "📋 **Inyong mga Nakatalang Gamot sa E-KALINGA**\n\n" +
                        healthContext.trim() + "\n\n" +
                        "💡 *Mahalagang Paalala: Inumin ang inyong maintenance medications sa tamang oras araw-araw (Mon-Sun) ayon sa tagubilin ng inyong doktor upang mapanatiling kontrolado ang inyong presyon at kalusugan.*"
            )
        }

        // 3. BLOOD PRESSURE / HYPERTENSION / HIGH BLOOD
        if (!isMissedDoseQuestion && (q.contains("blood pressure") || q.contains("high blood") || q.contains("bp") || q.contains("altapresyon") ||
            q.contains("presyon") || q.contains("batok") || q.contains("mataas ang bp") || q.contains("amlodipine") || q.contains("losartan"))) {
            return TriageResult(
                responseText = "❤️ **Blood Pressure Guidance / Gabay sa Blood Pressure at High Blood (Altapresyon)**\n\n" +
                        "Ang normal na presyon para sa karamihan ng matatanda ay mas mababa sa **120/80 mmHg** hanggang **130/80 mmHg**.\n\n" +
                        "• **Kung Mataas ang BP (140/90 pataas)**:\n" +
                        "  1. Maupo at magpahinga nang tahimik sa loob ng 15 minuto. Huminga nang malalim at dahan-dahan.\n" +
                        "  2. Suriin kung nainom ninyo ang inyong maintenance gamot (tulad ng Amlodipine, Losartan, o Metoprolol).\n" +
                        "  3. Uminom ng 1 basong malinis na tubig.\n" +
                        "• **Pagkaing Dapat Iwasan**: Bawasan ang maaalat (toyo, patis, bagoong, chicharon, de-lata, instant noodles) at mga mamantikang pagkain.\n" +
                        "• **Kailan Dapat Mag-alala**: Kung ang BP ay 180/120 pataas, o may kasamang paninikip ng dibdib, labis na pananakit ng ulo, o pamamanhid, humingi agad ng tulong medikal o gamitin ang SOS button."
            )
        }

        // 4. LOW BLOOD PRESSURE (MABABA ANG BP / HYPOTENSION)
        if (q.contains("mababa ang bp") || q.contains("low blood") || q.contains("hypotension") || q.contains("bagsak ang bp")) {
            return TriageResult(
                responseText = "📉 **Gabay sa Mababang Blood Pressure (Hypotension)**\n\n" +
                        "Maituturing na mababa ang BP kapag ito ay mas mababa sa **90/60 mmHg**.\n\n" +
                        "• **Mga Sintomas**: Pagkahilo, panlalabo ng paningin, panghihina, o pakiramdam na hihimatayin kapag biglang tumayo (Orthostatic Hypotension).\n" +
                        "• **Agad na Gagawin**:\n" +
                        "  1. Maupo o humiga agad upang hindi mabuwal o matumba.\n" +
                        "  2. Uminom ng 1–2 basong tubig upang madagdagan ang volume ng dugo.\n" +
                        "  3. Huwag biglang tatayo mula sa pagkahiga; umupo muna sa gilid ng kama nang 1 minuto bago tumayo.\n" +
                        "• **Kumonsulta sa Doktor**: Kung madalas mangyari, maaaring kailanganing ayusin ng doktor ang dosis ng inyong maintenance na pampababa ng presyon."
            )
        }

        // 5. DIABETES / BLOOD SUGAR / ASUKAL SA DUGO
        if (q.contains("diabetes") || q.contains("sugar") || q.contains("asukal") || q.contains("metformin") ||
            q.contains("gliclazide") || q.contains("matamis") || q.contains("insulin") || q.contains("glucose")) {
            return TriageResult(
                responseText = "🩸 **Gabay sa Diabetes at Blood Sugar para sa Nakatatanda**\n\n" +
                        "Ang target Fasting Blood Sugar (FBS) ay karaniwang **80 hanggang 130 mg/dL**.\n\n" +
                        "• **Tamang Pag-inom ng Gamot**: Inumin ang Metformin kasabay o pagkatapos kumain upang maiwasan ang pananakit o pangangasim ng tiyan.\n" +
                        "• **Senyales ng Low Sugar (Hypoglycemia - Lubhang Mapanganib)**:\n" +
                        "  - Panginginig ng kamay, malamig na pawis, matinding gutom, at pagkahilo.\n" +
                        "  - *Aksyon*: Uminom agad ng kalahating basong juice o kumain ng 1 kutsaritang asukal o kendi.\n" +
                        "• **Pagkain**: Limitahan ang matatamis na inumin, kakanin, puting tinapay, at labis na kanin. Mas mainam ang gulay, oatmeal, at isda."
            )
        }

        // 6. HEADACHE / SAKIT NG ULO / MIGRANE
        if (q.contains("headache") || q.contains("sakit ng ulo") || q.contains("masakit ang ulo") || q.contains("migraine") || q.contains("kirot sa ulo")) {
            return TriageResult(
                responseText = "💆 **Payo para sa Sakit ng Ulo (Headache)**\n\n" +
                        "• **Suriin ang Blood Pressure**: Sa mga nakatatanda, ang biglaang pagsakit ng ulo o batok ay maaaring senyales ng pagtaas ng presyon.\n" +
                        "• **Hydration**: Uminom ng 1–2 basong tubig dahil madalas sanhi ng sakit ng ulo ang dehydration.\n" +
                        "• **Magpahinga sa Madilim at Tahimik na Kwarto**: Ipikit ang mga mata at iwasan ang screen ng cellphone o telebisyon.\n" +
                        "• **Gamot**: Ligtas uminom ng Paracetamol (500mg) pagkatapos kumain. Iwasan ang Mefenamic Acid kung may high blood o problema sa bato nang walang reseta ng doktor."
            )
        }

        // 7. DIZZINESS / NAHIHILO / VERTIGO / PAGKAHILO
        if (q.contains("nahihilo") || q.contains("dizziness") || q.contains("vertigo") || q.contains("hilo") || q.contains("umiikot")) {
            return TriageResult(
                responseText = "🌀 **Payo para sa Pagkahilo at Vertigo**\n\n" +
                        "• **Mag-ingat sa Pagbagsak (Pinakamahalaga)**: Maupo o humiga agad sa ligtas na lugar. Huwag piliting maglakad nang walang hawakan.\n" +
                        "• **Dahan-dahang Paggalaw**: Huwag biglang ibabaling ang ulo o biglang tatayo mula sa higaan.\n" +
                        "• **Tubig at Nutrisyon**: Ang kakulangan sa tubig o mababang asukal sa dugo ay karaniwang sanhi ng pagkahilo sa mga senior.\n" +
                        "• **Suriin ang Presyon**: Sukatin ang BP upang matiyak kung ito ay lubhang mataas o lubhang mababa."
            )
        }

        // 8. ARTHRITIS / JOINT PAIN / RAYUMA / GOUT / TUHOD
        if (q.contains("rayuma") || q.contains("arthritis") || q.contains("tuhod") || q.contains("gout") ||
            q.contains("uric acid") || q.contains("kasukasuan") || q.contains("masakit ang tuhod") || q.contains("allopurinol")) {
            return TriageResult(
                responseText = "🦵 **Kaginhawahan para sa Rayuma at Pananakit ng Tuhod**\n\n" +
                        "• **Warm Compress**: Maglagay ng maligamgam na tuwalya o hot water bag sa naninigas na tuhod tuwing umaga (15 minuto).\n" +
                        "• **Banayad na Ehersisyo**: Ang simpleng pag-unat habang nakaupo o maikling paglalakad sa patag na sahig ay nagpapanatili ng lubricasyon ng joints.\n" +
                        "• **Kung may Gout (Mataas ang Uric Acid)**: Iwasan ang lamang-loob, tahong, talaba, sardinas, bagoong, at labis na pulang karne. Uminom ng maraming tubig upang mailabas ang uric acid sa ihi."
            )
        }

        // 9. COUGH, COLDS, FLU & FEVER / UBO, SIPON, LAGNAT
        if (q.contains("ubo") || q.contains("sipon") || q.contains("lagnat") || q.contains("fever") ||
            q.contains("cough") || q.contains("trangkaso") || q.contains("plema") || q.contains("halak")) {
            return TriageResult(
                responseText = "🍵 **Gabay para sa Ubo, Sipon, at Lagnat**\n\n" +
                        "• **Sapat na Tubig at Salabat**: Uminom ng 8 basong maligamgam na tubig, sabaw, o maligamgam na kalamansi na may kaunting pulot-pukyutan (honey) upang lumabnaw ang plema.\n" +
                        "• **Lagnat**: Para sa lagnat na 37.8°C pataas, uminom ng Paracetamol 500mg tuwing 4–6 na oras kung kailangan (maximum 3000mg kada araw sa senior). Punasan ang noo at leeg ng maligamgam na bimpo.\n" +
                        "• **Pahinga**: Magpahinga sa preskong kwarto at iwasan ang malamig na inumin.\n" +
                        "⚠️ *Kung may kasamang hirap sa paghinga o kulay kalawang na plema, ipatingin agad sa doktor.*"
            )
        }

        // 10. ACID REFLUX / GERD / SIKMURA / HEARTBURN
        if (q.contains("gerd") || q.contains("acid") || q.contains("sikmura") || q.contains("sinisikmura") ||
            q.contains("heartburn") || q.contains("omeprazole") || q.contains("pangangasim")) {
            return TriageResult(
                responseText = "🥛 **Gabay para sa Acid Reflux (GERD) at Pananakit ng Sikmura**\n\n" +
                        "• **Tamang Oras ng Gamot**: Inumin ang Omeprazole o Pantoprazole 30 minuto bago ang unang kain sa umaga nang may laman ang sikmura.\n" +
                        "• **Huwag Humiga Pagkakain**: Maghintay ng 2 hanggang 3 oras pagkatapos kumain bago mahiga upang hindi umakyat ang asido sa lalamunan.\n" +
                        "• **Pagkaing Iwasan**: Bawasan ang kape, tsokolate, maaanghang, kamatis, softdrinks, at matatabang pagkain.\n" +
                        "• **Maliit na Pagkain**: Mas mainam ang madalas ngunit paunti-unting pagkain kaysa maramihang kainan."
            )
        }

        // 11. DIARRHEA / LBM / PAGTATAE
        if (q.contains("diarrhea") || q.contains("lbm") || q.contains("pagtatae") || q.contains("nagtatae") || q.contains("loose bowel")) {
            return TriageResult(
                responseText = "🧻 **Lunas at Pag-iingat sa Pagtatae (LBM)**\n\n" +
                        "• **Oral Rehydration Salts (ORS) / Oresol (Pinakamahalaga)**: Ang matatanda ay madaling ma-dehydrate sa pagtatae. Uminom ng 1 basong timplang ORS o sabaw ng buko pagkatapos ng bawat pagdumi.\n" +
                        "• **BRAT Diet**: Kumain muna ng **B**anana (saging), **R**ice (lugaw), **A**pplesauce, at **T**oast (tinapay).\n" +
                        "• **Iwasan Muna**: Gatas, kape, mamantika, at maanghang na ulam.\n" +
                        "⚠️ *Kung may kasamang dugo sa dumi o mataas na lagnat, pumunta agad sa pinakamalapit na klinika.*"
            )
        }

        // 12. CONSTIPATION / HINDI MAKADUMI / MATIGAS ANG DUMI
        if (q.contains("constipation") || q.contains("di makadumi") || q.contains("hindi makadumi") || q.contains("matigas ang dumi") || q.contains("hirap dumumi")) {
            return TriageResult(
                responseText = "🍏 **Gabay para sa Hirap sa Pagdumi (Constipation)**\n\n" +
                        "• **Dagdag na Hibla (Fiber)**: Kumain ng hinog na papaya, prunes, mansanas na may balat, oatmeal, at berdeng gulay.\n" +
                        "• **Maraming Tubig**: Uminom ng 6 hanggang 8 basong tubig araw-araw. Ang maligamgam na tubig pagkagising sa umaga ay nagpapasigla sa bituka.\n" +
                        "• **Pagkilos**: Ang simpleng paglalakad ay nakatutulong sa natural na paggalaw ng inyong tiyan.\n" +
                        "• Huwag sanayin ang sarili sa labis na pampadumi (laxatives) nang walang payo ng manggagamot."
            )
        }

        // 13. SLEEP & INSOMNIA / HIRAP MAKATULOG / PUYAT
        if (q.contains("sleep") || q.contains("insomnia") || q.contains("di makatulog") || q.contains("hirap matulog") || q.contains("puyat")) {
            return TriageResult(
                responseText = "🌙 **Gabay para sa Mahimbing na Tulog ng Senior**\n\n" +
                        "• **Permanenteng Oras**: Matulog at gumising sa parehong oras araw-araw upang masanay ang body clock.\n" +
                        "• **Iwasan ang Kape sa Hapon**: Huwag uminom ng kape, tsokolate, o matapang na tsaa pagkalipas ng 2:00 PM.\n" +
                        "• **Presko at Madilim na Kwarto**: Panatilihing tahimik, mahina ang ilaw, at presko ang kwarto.\n" +
                        "• **Pampakalma**: Uminom ng maligamgam na gatas o chamomile tea 30 minuto bago mahiga."
            )
        }

        // 14. MISSED DOSE / NAKALIMUTANG GAMOT / MEDICATION SAFETY
        if (isMissedDoseQuestion) {
            return TriageResult(
                responseText = "💊 **Medication Safety: Gabay sa Nakalimutang Gamot (Missed Dose Safety)**\n\n" +
                    "• **Gintong Panuntunan**: **HUWAG KAILANMAN DOBLEHIN** ang susunod na dosis upang mabawi ang nakaligtaang gamot. Never double up on a missed dose.\n" +
                        "• **Kung Ilang Oras Pa Lang**: Inumin ito agad kapag naalala.\n" +
                        "• **Kung Malapit na ang Susunod na Oras**: Laktawan na ang nakaligtaang dosis at inumin na lamang ang susunod sa nakatakdang oras.\n" +
                        "• **Tip sa E-KALINGA**: Gamitin ang **Meds tab** upang mag-set ng automated alarm mula **Mon hanggang Sun** nang hindi makalimot."
            )
        }

        // 15. DIET, COFFEE, SALT & CHOLESTEROL / PAGKAIN
        if (q.contains("kape") || q.contains("coffee") || q.contains("diet") || q.contains("bawal kainin") ||
            q.contains("pagkain") || q.contains("cholesterol") || q.contains("taba")) {
            return TriageResult(
                responseText = "🥗 **Gabay sa Masustansyang Pagkain para sa Senior Citizen**\n\n" +
                        "• **Kape**: Ligtas ang 1 tasa sa umaga para sa karamihan, ngunit iwasan kung may palpitation o hindi makontrol ang high blood.\n" +
                        "• **Bawas-Asin**: Hanggang 1 kutsaritang asin lamang bawat araw. Gumamit ng bawang, sibuyas, luya, at kalamansi bilang pampalasa.\n" +
                        "• **Pusong Malusog**: Piliin ang isda (bangus, tilapia, salmon), tofu, at sariwang gulay. Bawasan ang taba ng baboy, balat ng manok, at pritong pagkain.\n" +
                        "• **Tubig**: Uminom ng 6–8 basong tubig bawat araw upang maingatan ang inyong bato (kidneys)."
            )
        }

        // 16. SENIOR SAFETY, FALL PREVENTION & HOME CARE / PAGKADULAS
        if (q.contains("nadulas") || q.contains("fall") || q.contains("safety") || q.contains("kaligtasan") || q.contains("banyo")) {
            return TriageResult(
                responseText = "🏡 **Gabay sa Kaligtasan at Pag-iwas sa Pagkadulas**\n\n" +
                        "Ang pagkadulas o fall ang isa sa pangunahing sanhi ng pinsala sa mga senior citizen.\n\n" +
                        "• **Banyo**: Maglagay ng rubber mat o anti-slip tiles at grab bars sa tabi ng inidoro at paliguan.\n" +
                        "• **Ilaw**: Siguraduhing may nightlight sa daanan mula sa kwarto patungong banyo.\n" +
                        "• **Tsinelas**: Magsuot ng tsinelas na may gomang hindi madulas (rubber sole) sa loob ng bahay.\n" +
                        "• **Emergency**: Kung sakaling matumba o hindi makatayo, gamitin agad ang E-KALINGA SOS button upang maabisuhan ang inyong pamilya."
            )
        }

        // 17. SENIOR CITIZEN DISCOUNTS & BENEFITS / PHILHEALTH
        if (q.contains("discount") || q.contains("senior citizen") || q.contains("philhealth") || q.contains("bawas") || q.contains("benepisyo")) {
            return TriageResult(
                responseText = "🎫 **Mga Karapatan at Benepisyo ng Senior Citizen sa Pilipinas**\n\n" +
                        "• **20% Discount + VAT Exemption**: Sa mga iniresetang gamot, bitamina, medical supplies, at doctor's professional fees (Republic Act 9994).\n" +
                        "• **PhilHealth Coverage**: Lahat ng senior citizens ay awtomatikong miyembro ng PhilHealth sa ilalim ng RA 10645.\n" +
                        "• **Konsulta Package**: Libreng primary care check-up at piling laboratory tests sa mga akreditadong PhilHealth Konsulta clinics."
            )
        }

        // 18. INTELLIGENT DYNAMIC FALLBACK
        return TriageResult(
            responseText = "💡 **E-KALINGA Chatbot Advice**\n\n" +
                    "**E-KALINGA Chatbot guidance**\n\n" +
                    "Salamat po sa inyong pagtatanong ukol sa: *\"$query\"*.\n\n" +
                    "Para sa inyong kalusugan at kaligtasan bilang senior citizen:\n" +
                    "• **Subaybayan ang Nararamdaman**: Alamin kung kailan nagsimula ang sintomas at kung may kaakibat na pananakit o pagkahilo.\n" +
                    "• **Regular na Gamot**: Tiyaking naiinom ang inyong mga nakatakdang maintenance medications araw-araw (Mon-Sun).\n" +
                    "• **Pahinga at Tubig**: Siguraduhing may sapat na tulog at umiinom ng malinis na tubig.\n" +
                    "• **Kumonsulta sa Manggagamot**: Para sa partikular na reseta o malubhang karamdaman, mangyaring kumonsulta sa inyong doktor.\n\n" +
                    "May partikular pa po ba kayong nararamdaman o katanungan tungkol sa inyong gamot?"
        )
    }
}

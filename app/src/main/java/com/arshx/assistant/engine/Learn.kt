package com.arshx.assistant.engine

/**
 * "Learn from me": finds plain facts the user states about themselves ("my name is Arsh", "I run a brand called CartoniQ",
 * "mera naam Arsh hai") and returns short notes. Rule-based on purpose: it is predictable, runs instantly and never sends
 * anything anywhere. The user can see and delete every note in Personal memory.
 */
object Learn {
    private val rules: List<Pair<Regex, (MatchResult) -> String>> = listOf(
        Regex("""\b(?:my name is|call me|i am called|i'm called)\s+([A-Za-z][A-Za-z .'-]{1,30}?)(?=[.,!?]|$| and | but | because | who | which )""", RegexOption.IGNORE_CASE) to { m -> "The user's name is ${tidy(m.groupValues[1])}." },
        Regex("""\bmera naam\s+([A-Za-z][A-Za-z .'-]{1,30}?)\s+(?:hai|h)\b""", RegexOption.IGNORE_CASE) to { m -> "The user's name is ${tidy(m.groupValues[1])}." },
        Regex("""\bmy (?:business|brand|company|startup|studio|app) (?:is|is called|name is)\s+([A-Za-z0-9][A-Za-z0-9 &'-]{1,40}?)(?=[.,!?]|$| and | but | because | who | which )""", RegexOption.IGNORE_CASE) to { m -> "The user's business or brand is ${tidy(m.groupValues[1])}." },
        Regex("""\bi (?:run|own|founded|started)\s+(?:a |an |the )?(?:business|brand|company|startup|studio)?\s*(?:called|named)\s+([A-Za-z0-9][A-Za-z0-9 &'-]{1,40}?)(?=[.,!?]|$| and | but | because | who | which )""", RegexOption.IGNORE_CASE) to { m -> "The user's business or brand is ${tidy(m.groupValues[1])}." },
        Regex("""\bi work (?:at|for|as)\s+([A-Za-z0-9][A-Za-z0-9 &'-]{2,40}?)(?=[.,!?]|$| and | but | because | who | which )""", RegexOption.IGNORE_CASE) to { m -> "The user works ${if (m.value.contains(" as ", true)) "as" else "at"} ${tidy(m.groupValues[1])}." },
        Regex("""\bmy (?:tech )?stack (?:is|includes|=)\s*:?\s*([A-Za-z0-9][A-Za-z0-9 ,+#./&'-]{1,60}?)(?=[.!?](?:\s|$)|$| but | because )""", RegexOption.IGNORE_CASE) to { m -> "The user's tech stack: ${tidy(m.groupValues[1], 60)}." },
        Regex("""\bi (?:code|program|develop|build apps?|write code) (?:in|with|using)\s+([A-Za-z0-9][A-Za-z0-9 ,+#./&'-]{1,60}?)(?=[.!?](?:\s|$)|$| but | because )""", RegexOption.IGNORE_CASE) to { m -> "The user's tech stack: ${tidy(m.groupValues[1], 60)}." },
        Regex("""\bi(?: am|'m|’m) (?:building|making|developing|working on)\s+(?:a |an |the )?([A-Za-z0-9][A-Za-z0-9 &'.-]{2,50}?)(?=[.!?]|$| but | because | in | with | using )""", RegexOption.IGNORE_CASE) to { m -> "The user is building ${tidy(m.groupValues[1], 50)}." },
        Regex("""\bi (?:live|stay) in\s+([A-Za-z][A-Za-z '-]{2,30}?)(?=[.,!?]|$| and | but | because | who | which )""", RegexOption.IGNORE_CASE) to { m -> "The user lives in ${tidy(m.groupValues[1])}." },
        Regex("""\bi(?: am|'m|’m) (?:a|an)\s+([A-Za-z][A-Za-z -]{2,30}?)(?=[.,!?]|$| and | who | from )""", RegexOption.IGNORE_CASE) to { m -> "The user is a ${tidy(m.groupValues[1])}." },
        Regex("""\bi (?:really )?(?:like|love|prefer|enjoy)\s+([A-Za-z0-9][A-Za-z0-9 ,&'-]{2,40}?)(?=[.!?]|$| but | because )""", RegexOption.IGNORE_CASE) to { m -> "The user likes ${tidy(m.groupValues[1])}." },
        Regex("""\bi (?:don't|do not|dont) like\s+([A-Za-z0-9][A-Za-z0-9 ,&'-]{2,40}?)(?=[.!?]|$| but | because )""", RegexOption.IGNORE_CASE) to { m -> "The user does not like ${tidy(m.groupValues[1])}." },
        Regex("""\bplease (?:always|reply|answer|talk|speak)\s+(?:in\s+)?([A-Za-z ,'-]{3,40}?)(?=[.!?]|$)""", RegexOption.IGNORE_CASE) to { m -> "The user prefers: ${tidy(m.groupValues[1])}." },
    )

    /** Facts about health, beliefs, politics, sexuality, money, ID numbers and contact details are never saved automatically. */
    private val sensitive = Regex(
        """\b(health|sick|ill|illness|disease|diabet\w*|cancer|depress\w*|anxiety|medic\w*|pregnan\w*|disabled|disability|therap\w*|religio\w*|muslim|hindu|christian|sikh|jewish|buddhist|atheist|politic\w*|party|vote|voting|gay|lesbian|bisexual|transgender|sexual\w*|password|passcode|pin|otp|card|bank|account|salary|income|loan|debt|aadhaar|aadhar|pan|passport|ssn|address|phone number|email|e-mail|whatsapp)\b""",
        RegexOption.IGNORE_CASE,
    )
    fun isSensitive(t: String) = sensitive.containsMatchIn(t)

    private fun tidy(s: String, max: Int = 40) = s.trim().trimEnd('.', ',', '!', '?', ' ').replace(Regex("\\s+"), " ").take(max)

    /** Up to 3 short notes from one message. Skips questions and very long messages (pasted text). */
    fun extract(text: String): List<String> {
        val t = text.trim()
        if (t.length > 400 || t.startsWith("/")) return emptyList()
        val out = LinkedHashSet<String>()
        for (sentence in t.split(Regex("(?<=[.!?\\n])\\s+"))) {
            if (sentence.endsWith("?") || isSensitive(sentence)) continue
            for ((re, f) in rules) {
                val m = re.find(sentence) ?: continue
                val note = f(m)
                if (note.length in 12..140) out.add(note)
            }
        }
        return out.take(3)
    }
}

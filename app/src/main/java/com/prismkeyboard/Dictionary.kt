package com.prismkeyboard

import java.util.Locale

/**
 * Built-in dictionary used for word suggestions and basic autocorrection.
 *
 * Everything is local. No typed text is ever logged or transmitted.
 */
object Dictionary {

    private const val ENGLISH = "en"
    private const val HINDI = "hi"

    // Common English words, roughly frequency ordered.
    private val ENGLISH_WORDS = listOf(
        "the", "be", "to", "of", "and", "a", "in", "that", "have", "i",
        "it", "for", "not", "on", "with", "he", "as", "you", "do", "at",
        "this", "but", "his", "by", "from", "they", "we", "say", "her", "she",
        "or", "an", "will", "my", "one", "all", "would", "there", "their", "what",
        "so", "up", "out", "if", "about", "who", "get", "which", "go", "me",
        "when", "make", "can", "like", "time", "no", "just", "him", "know", "take",
        "people", "into", "year", "your", "good", "some", "could", "them", "see", "other",
        "than", "then", "now", "look", "only", "come", "its", "over", "think", "also",
        "back", "after", "use", "two", "how", "our", "work", "first", "well", "way",
        "even", "new", "want", "because", "any", "these", "give", "day", "most", "us",
        "is", "was", "are", "were", "been", "being", "has", "had", "does", "did",
        "would", "could", "should", "may", "might", "must", "shall", "can", "need",
        "dare", "used", "going", "come", "came", "see", "saw", "go", "went", "gone",
        "make", "made", "take", "took", "get", "got", "say", "said", "tell", "told",
        "ask", "asked", "work", "worked", "seem", "seemed", "feel", "felt", "try", "tried",
        "leave", "left", "put", "puts", "let", "lets", "call", "called", "need", "needed",
        "want", "wanted", "like", "liked", "love", "loved", "know", "knew", "think", "thought",
        "understand", "understood", "mean", "meant", "find", "found", "give", "gave", "tell", "told",
        "show", "showed", "showed", "keep", "kept", "send", "sent", "spend", "spent",
        "stand", "stood", "understand", "wake", "woke", "wear", "wore", "win", "won",
        "write", "wrote", "eat", "ate", "drink", "drank", "sleep", "slept", "run", "ran",
        "speak", "spoke", "read", "read", "ride", "rode", "ring", "rang", "rise", "rose",
        "good", "bad", "better", "best", "worse", "worst", "big", "small", "large", "little",
        "high", "low", "long", "short", "new", "old", "young", "right", "wrong", "true",
        "false", "hard", "easy", "simple", "complex", "fast", "slow", "quick", "quiet", "loud",
        "happy", "sad", "angry", "cold", "hot", "warm", "cool", "free", "busy", "early",
        "late", "first", "last", "next", "previous", "same", "different", "other", "another",
        "many", "much", "more", "most", "few", "several", "some", "any", "all", "none",
        "both", "each", "every", "either", "neither", "own", "such", "very", "quite", "really",
        "just", "only", "even", "still", "already", "yet", "soon", "now", "today", "tomorrow",
        "yesterday", "morning", "afternoon", "evening", "night", "week", "month", "year",
        "time", "way", "day", "man", "woman", "child", "boy", "girl", "people", "person",
        "friend", "family", "home", "house", "room", "door", "window", "table", "chair",
        "bed", "food", "water", "bread", "meat", "fruit", "apple", "banana", "orange",
        "car", "bus", "train", "plane", "bike", "road", "street", "city", "town", "country",
        "world", "earth", "sun", "moon", "star", "sky", "sea", "river", "tree", "flower"
    )

    // Common Hindi words (Devanagari).
    private val HINDI_WORDS = listOf(
        "नमस्ते", "कैसे", "हैं", "हूँ", "है", "थी", "था", "थे", "रहा", "रही",
        "क्या", "कौन", "कहाँ", "कब", "क्यों", "कैसे", "कितना", "कौन सा",
        "मैं", "हम", "तुम", "आप", "यह", "वह", "ये", "वे", "मेरा", "तुम्हारा",
        "अच्छा", "बहुत", "काम", "पानी", "खाना", "घर", "स्कूल", "कॉलेज",
        "किताब", "दोस्त", "परिवार", "प्यार", "दुख", "खुशी", "समय", "आज",
        "कल", "सुबह", "शाम", "रात", "दिन", "सप्ताह", "महीना", "साल",
        "रास्ता", "शहर", "गाँव", "देश", "दुनिया", "सूरज", "चाँद", "तारा",
        "पेड़", "फूल", "हवा", "बरसात", "ठंड", "गर्मी", "हँसी", "मुस्कान"
    )

    // Committed words remembered by the keyboard (persisted by the UI layer as CSV).
    var recentWords: List<String> = emptyList()
        private set

    fun setRecentWords(words: List<String>) {
        recentWords = words
    }

    /**
     * Suggestions for a prefix, most relevant first (max 8).
     */
    fun suggestionsFor(prefix: String, lang: String = ENGLISH): List<String> {
        if (prefix.isBlank()) return emptyList()
        val lower = prefix.lowercase()
        val words = if (lang == HINDI) HINDI_WORDS else ENGLISH_WORDS

        val exact = recentWords.filter { it.lowercase().startsWith(lower) }
        val fromDict = words.filter { it.startsWith(lower, ignoreCase = true) }
            .sortedByDescending { it.length } // longer/complete matches first
            .take(8 - exact.size)
        return (exact + fromDict).distinct().take(8)
    }

    /**
     * Basic autocorrection: returns a corrected word if the input is close to a
     * dictionary word (edit distance 1 for short words, 2 for longer ones) and
     * the input itself is not a known word.
     */
    fun autocorrect(word: String, lang: String = ENGLISH): String? {
        if (word.length < 3) return null
        val words = if (lang == HINDI) HINDI_WORDS else ENGLISH_WORDS
        if (words.any { it.equals(word, ignoreCase = true) }) return null
        val maxDistance = if (word.length <= 4) 1 else 2
        var best: String? = null
        var bestDistance = Int.MAX_VALUE
        for (candidate in words) {
            val d = editDistance(word.lowercase(), candidate.lowercase())
            if (d <= maxDistance && d < bestDistance) {
                bestDistance = d
                best = candidate
            }
        }
        return best
    }

    fun contains(word: String, lang: String = ENGLISH): Boolean {
        val words = if (lang == HINDI) HINDI_WORDS else ENGLISH_WORDS
        return words.any { it.equals(word, ignoreCase = true) }
    }

    private fun editDistance(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[a.length][b.length]
    }

}

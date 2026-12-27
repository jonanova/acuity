package com.upmixtrainer.language

import java.util.Locale

/** The languages of the app. */
enum class Language(
    /** Two letters, as in the settings file. */
    val code: String,
    /** What it is called by those who speak it, so that they find it whatever the app speaks. */
    val ownName: String,
) {
    ENGLISH("en", "English"),
    GERMAN("de", "Deutsch");

    companion object {
        /** What the app speaks at the moment. Only the front ends set it. */
        @Volatile
        var current: Language = ENGLISH

        fun of(code: String?): Language? = entries.firstOrNull { it.code == code }

        /** For somebody who has not chosen yet: German on a German computer, English on any other. */
        fun ofComputer(locale: Locale = Locale.getDefault()): Language = of(locale.language) ?: ENGLISH
    }
}

/**
 * A text in every language of the app.
 *
 * Both are written in the same place. So nobody can add a text in one language
 * and forget the other, and a text that is already on the screen can change its
 * language. Everything that ends up in front of the listener is made of these.
 *
 * Put [en] into English sentences and [de] into German ones. The object itself,
 * put into a sentence by mistake, reads "Words(en=…", which `EveryTextTest` finds.
 */
data class Words(val en: String, val de: String) {

    /** In the language the app speaks now. */
    val text: String get() = inLanguage(Language.current)

    fun inLanguage(language: Language): String = when (language) {
        Language.ENGLISH -> en
        Language.GERMAN -> de
    }

    operator fun plus(other: Words) = Words(en + other.en, de + other.de)

    operator fun plus(other: String) = Words(en + other, de + other)

    fun isEmpty(): Boolean = en.isEmpty()

    fun isNotEmpty(): Boolean = !isEmpty()

    companion object {
        val NONE = Words("", "")

        /** For names and anything else that is the same in every language. */
        fun same(text: String) = Words(text, text)

        /** "55 %" for a share of 0.55. The answers of some exercises are written like this too. */
        fun percent(share: Double) = same("${(share * 100 + 1e-6).toInt()} %") // 0.29 * 100 is 28.999999999999996.

        /** "0.5 dB" and "0,5 dB". */
        fun figure(text: String) = Words(text, text.replace(Regex("(?<=\\d)\\.(?=\\d)"), ","))
    }
}

/** A text of the screen itself, in the language the app speaks now. */
fun tr(en: String, de: String): String = Words(en, de).text

/** "a, b, c" */
fun List<Words>.joined(separator: String): Words =
    Words(joinToString(separator) { it.en }, joinToString(separator) { it.de })

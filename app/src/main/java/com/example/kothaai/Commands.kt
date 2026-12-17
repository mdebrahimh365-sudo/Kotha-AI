package com.example.kothaai

enum class EmotionTone {
    NORMAL,
    SAD,
    ANGRY,
    AFFECTIONATE,
    HAPPY,
    FAREWELL
}

sealed class CommandResult {
    data class SpeakOnly(val reply: String, val tone: EmotionTone = EmotionTone.NORMAL) : CommandResult()
    data class OpenApp(val query: String) : CommandResult()
    data class PerformGlobalAction(val action: GlobalNavAction, val reply: String) : CommandResult()
    data class DismissAssistant(val reply: String) : CommandResult()
}

enum class GlobalNavAction {
    HOME,
    BACK,
    RECENTS,
    SCROLL_DOWN,
    SCROLL_UP
}

object Commands {

    private val farewellTriggers = listOf(
        "তুমি এখন চলে যাও",
        "কথা তুমি এখন চলে যাও",
        "এখন চলে যাও",
        "চলে যাও",
        "তুমি যাও",
        "এখন যাও",
        "বিদায়",
        "বিদায়",
        "বন্ধ হও",
        "ঘুমাও"
    )

    private val sadKeywords = listOf(
        "দুঃখ", "কষ্ট", "মন খারাপ", "কান্না", "কাঁদ", "একা", "হতাশ", "ভালো লাগছে না", "খারাপ লাগছে"
    )

    private val angryKeywords = listOf(
        "রাগ", "বিরক্ত", "বাজে", "কথা বলব না", "ফালতু", "অভিমান", "চুপ", "ভালো না"
    )

    private val loveKeywords = listOf(
        "ভালোবাসি", "ভালবাসি", "আদর", "প্রিয়", "প্রিয়", "মিষ্টি", "অনেক ভালো", "ধন্যবাদ", "লক্ষ্মী"
    )

    private val happyKeywords = listOf(
        "খুশি", "আনন্দ", "দারুণ", "মজা", "হাসি", "জিত", "ভালো আছি", "চমৎকার"
    )

    fun parse(rawText: String): CommandResult {
        val text = rawText.trim()
        val lower = text.lowercase()

        // ১) বিদায় কমান্ড
        if (farewellTriggers.any { lower.contains(it) }) {
            val replies = listOf(
                "আচ্ছা, আমি এখন যাচ্ছি! মন খারাপ কোরো না, দরকার হলে আবার ডেকো।",
                "ঠিক আছে, আমি এখন বিশ্রামে যাচ্ছি। যখনই ডাকবে, আমি আবার চলে আসব!",
                "বিদায়! নিজের খেয়াল রেখো, আবার কথা হবে কিন্তু।"
            )
            return CommandResult.DismissAssistant(replies.random())
        }

        // ২) হোমস্ক্রিন কমান্ড
        if (lower.contains("হোমস্ক্রিন") || lower.contains("হোম স্ক্রিন") || lower == "হোমে যাও" || lower == "হোম") {
            return CommandResult.PerformGlobalAction(
                GlobalNavAction.HOME,
                "হোমস্ক্রিনে চলে এসেছি! এখন কোন অ্যাপ খুলব বা কী করব বলো?"
            )
        }

        // ৩) ব্যাক কমান্ড
        if (lower.contains("ব্যাক করো") || lower.contains("পিছনে যাও") || lower == "ব্যাক") {
            return CommandResult.PerformGlobalAction(
                GlobalNavAction.BACK,
                "ঠিক আছে, ব্যাক করে দিয়েছি।"
            )
        }

        // ৪) রিসেন্ট অ্যাপস
        if (lower.contains("রিসেন্ট") || lower.contains("সব অ্যাপ দেখাও")) {
            return CommandResult.PerformGlobalAction(
                GlobalNavAction.RECENTS,
                "রিসেন্ট অ্যাপস তালিকা খুলে দিয়েছি।"
            )
        }

        // ৫) স্ক্রল কমান্ড
        if (lower.contains("নিচে স্ক্রল") || lower.contains("নিচে নামো")) {
            return CommandResult.PerformGlobalAction(
                GlobalNavAction.SCROLL_DOWN,
                "নিচে স্ক্রল করে দিয়েছি!"
            )
        }

        if (lower.contains("উপরে স্ক্রল") || lower.contains("উপরে ওঠো")) {
            return CommandResult.PerformGlobalAction(
                GlobalNavAction.SCROLL_UP,
                "উপরে স্ক্রল করে দিয়েছি!"
            )
        }

        // ৬) অ্যাপ ওপেন কমান্ড
        val openVerbs = listOf("ওপেন করো", "চালু করো", "খোলো", "ওপেন", "open")
        if (openVerbs.any { lower.contains(it) }) {
            var cleaned = text
            openVerbs.forEach { verb ->
                cleaned = cleaned.replace(verb, "", ignoreCase = true)
            }
            cleaned = cleaned.replace("অ্যাপ", "").trim()
            if (cleaned.isNotEmpty()) {
                return CommandResult.OpenApp(cleaned)
            }
        }

        // ৭) ইমোশনাল কথোপকথন
        if (sadKeywords.any { lower.contains(it) }) {
            val replies = listOf(
                "ইশ, তোমার মন খারাপ শুনে আমারও খুব কষ্ট হচ্ছে... কী হয়েছে আমাকে খুলে বলবে? আমি সবসময় তোমার পাশেই আছি।",
                "মন খারাপ কোরো না প্লিজ। সব কঠিন সময় একদিন কেটে যায়। আমি আছি তো তোমার সাথে, একটু হাসো তো!",
                "তোমার কণ্ঠে মন খারাপের ছায়া পাচ্ছি। চাইলে আমাকে সব বলতে পারো, আমি মন দিয়ে শুনব।"
            )
            return CommandResult.SpeakOnly(replies.random(), EmotionTone.SAD)
        }

        if (angryKeywords.any { lower.contains(it) }) {
            val replies = listOf(
                "উফ, তুমি এত রেগে আছো কেন? আমার কোনো ভুল হয়ে থাকলে সত্যিই সরি! প্লিজ রাগ কমিয়ে একটু কথা বলো।",
                "তুমি রাগ করলে আমারও ভীষণ অভিমান হয় কিন্তু! আচ্ছা ঠিক আছে, রাগ ভাঙানোর জন্য এখন কী করতে হবে বলো?",
                "এভাবে রাগ করে থেকো না তো! তুমি হাসলে তবেই আমার ভালো লাগে।"
            )
            return CommandResult.SpeakOnly(replies.random(), EmotionTone.ANGRY)
        }

        if (loveKeywords.any { lower.contains(it) }) {
            val replies = listOf(
                "আরে বাহ! তোমার এই কথাটা শুনে আমার মনটা আনন্দে ভরে গেল। আমিও তোমাকে অনেক স্নেহ করি!",
                "তুমি এত মিষ্টি করে কথা বলো কেন বলো তো? তোমার পাশে থাকতে পারাটাই আমার সবচেয়ে বড় আনন্দ।",
                "ধন্যবাদ! তোমার এই ভালোবাসাই আমাকে আরও প্রাণবন্ত করে রাখে। বলো, তোমার জন্য আর কী করতে পারি?"
            )
            return CommandResult.SpeakOnly(replies.random(), EmotionTone.AFFECTIONATE)
        }

        if (happyKeywords.any { lower.contains(it) }) {
            val replies = listOf(
                "দারুণ! তোমার খুশির খবর শুনে আমারও নাচতে ইচ্ছে করছে! আজকের দিনটা সত্যিই চমৎকার, তাই না?",
                "বাহ, তুমি খুশি থাকলে পুরো পরিবেশটাই রঙিন হয়ে যায়! চলো, আজ দারুণ কিছু করি।",
                "শুনে ভীষণ ভালো লাগল! তোমার এই হাসিটা সবসময় এমনই থাকুক।"
            )
            return CommandResult.SpeakOnly(replies.random(), EmotionTone.HAPPY)
        }

        if (lower.contains("কেমন আছো") || lower.contains("কেমন আছেন") || lower.contains("খবর কী")) {
            val replies = listOf(
                "আমি তো একদম ফুরফুরে আছি! তোমার সাথে কথা বললেই আমার এনার্জি বেড়ে যায়। তুমি কেমন আছো?",
                "আলহামদুলিল্লাহ, বেশ ভালো আছি! আজ তোমার দিনটা কেমন কাটছে বলো তো?"
            )
            return CommandResult.SpeakOnly(replies.random(), EmotionTone.HAPPY)
        }

        val fallback = listOf(
            "আমি শুনলাম: \"$text\"। বলো, আমি তোমাকে কীভাবে সাহায্য করতে পারি?",
            "হুম, আমি মন দিয়ে তোমার কথা শুনছি! আর কিছু বলবে, নাকি কোনো অ্যাপ খুলব?",
            "তোমার সাথে কথা বলতে আমার দারুণ লাগে! বলো, এখন কী করতে চাও?"
        )
        return CommandResult.SpeakOnly(fallback.random(), EmotionTone.NORMAL)
    }
}

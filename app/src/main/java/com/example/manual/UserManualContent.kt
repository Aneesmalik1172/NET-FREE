package com.example.manual

data class ManualSection(
    val id: String,
    val titleEn: String,
    val titleUr: String,
    val stepsEn: List<String>,
    val stepsUr: List<String>,
)

object UserManualCatalog {

    val sections: List<ManualSection> = listOf(
        ManualSection(
            id = "getting_started",
            titleEn = "1. Home & Optimization Session",
            titleUr = "1۔ ہوم اسکرین اور نیٹ ورک آپٹیمائزیشن",
            stepsEn = listOf(
                "Tap the large circular OPTIMIZE orb or 'Start Optimization' button on the Home screen to start continuous network stability monitoring.",
                "While active, the status badge displays 'Monitoring' and shows your live transport (Wi-Fi or Cellular), active DNS profile, and data traffic.",
                "To end background monitoring anytime, tap the 'Stop' button on the Home screen or 'Stop' directly inside the ongoing notification.",
            ),
            stepsUr = listOf(
                "ہوم اسکرین پر موجود بڑے گول 'OPTIMIZE' بٹن یا 'Start Optimization' پر ٹیپ کریں تاکہ مسلسل نیٹ ورک اسٹیبلٹی مانیٹرنگ شروع ہو جائے۔",
                "مانیٹرنگ کے دوران اسٹیٹس 'Monitoring' نظر آئے گا اور آپ کا فعال نیٹ ورک (وائی فائی یا موبائل ڈیٹا)، DNS پروفائل اور ڈیٹا ٹریفک دکھایا جائے گا۔",
                "کسی بھی وقت مانیٹرنگ بند کرنے کے لیے ہوم اسکرین یا نوٹیفکیشن میں موجود 'Stop' بٹن پر ٹیپ کریں۔",
            ),
        ),
        ManualSection(
            id = "one_tap_boost",
            titleEn = "2. One Tap Boost & Before/After Report",
            titleUr = "2۔ ون ٹیپ بوسٹ اور پہلے/بعد کی رپورٹ",
            stepsEn = listOf(
                "Tap 'One Tap Boost' on the Home screen to run a real 5-stage network diagnostic.",
                "NET FAST inspects your active connection, measures baseline Ping, Jitter, Packet Loss, Download and Upload speeds, clears stale app HTTP sockets, and benchmarks public DNS resolvers.",
                "After completion, review the genuine Before vs After Report card showing exact measured numbers and detected network notes without fake results.",
            ),
            stepsUr = listOf(
                "ہوم اسکرین پر 'One Tap Boost' بٹن پر ٹیپ کریں تاکہ 5 مرحلوں پر مشتمل اصل نیٹ ورک تشخیص شروع ہو سکے۔",
                "NET FAST آپ کے کنکشن کی جانچ کرتا ہے، پہلے کا پنگ، جٹر، پیکٹ لاس، ڈاؤن لوڈ اور اپ لوڈ اسپیڈ ناپتا ہے، پرانے ساکٹ کنکشن صاف کرتا ہے اور بہترین DNS تلاش کرتا ہے۔",
                "مکمل ہونے کے بعد حقیقی 'Before vs After Report' دیکھیں جس میں اصل نتائج اور نیٹ ورک کے مشورے دیے جاتے ہیں۔",
            ),
        ),
        ManualSection(
            id = "speed_ping_dns",
            titleEn = "3. Speed Test, Ping Test & DNS Optimization",
            titleUr = "3۔ اسپیڈ ٹیسٹ، پنگ ٹیسٹ اور DNS آپٹیمائزیشن",
            stepsEn = listOf(
                "Use 'Speed Test' to measure real Download Mbps and Upload Mbps over HTTPS.",
                "Use 'Ping Test' to measure live TCP latency (Ping), stability variance (Jitter), and Packet Loss percentage.",
                "Tap 'DNS Optimization' to compare Cloudflare (1.1.1.1), Google (8.8.8.8), and Quad9 (9.9.9.9), and tap 'Android Private DNS' to apply a system-wide Private DNS hostname in Android settings.",
            ),
            stepsUr = listOf(
                "اصل ڈاؤن لوڈ اور اپ لوڈ اسپیڈ (Mbps) چیک کرنے کے لیے 'Speed Test' استعمال کریں۔",
                "لائیو پنگ (Latency)، جٹر اور پیکٹ لاس فیصد جانچنے کے لیے 'Ping Test' پر ٹیپ کریں۔",
                "تیز ترین DNS جانچنے کے لیے 'DNS Optimization' کھولیں جہاں Cloudflare، Google اور Quad9 کا موازنہ ہوتا ہے، اور سسٹم سیٹنگز سے Android Private DNS سیٹ کریں۔",
            ),
        ),
        ManualSection(
            id = "gaming_mode",
            titleEn = "4. PUBG & Gaming Mode",
            titleUr = "4۔ PUBG اور گیمنگ موڈ",
            stepsEn = listOf(
                "Open the 'Gaming' tab from the bottom navigation bar or tap 'PUBG Gaming Mode' on the Home screen.",
                "Select your game (PUBG Mobile, BGMI, Free Fire, Call of Duty Mobile, or Other Online Games) and tap 'Run Probe' to check live game-route ping and stability.",
                "Follow the Stability Recommendations card for Wi-Fi 5 GHz, signal lock, and background download tips. NET FAST never modifies game files and is 100% anti-cheat safe.",
            ),
            stepsUr = listOf(
                "نیچے نیویگیشن بار سے 'Gaming' ٹیب کھولیں یا ہوم اسکرین پر 'PUBG Gaming Mode' پر ٹیپ کریں۔",
                "اپنی گیم (PUBG Mobile، BGMI، Free Fire، CODM وغیرہ) منتخب کریں اور لائیو پنگ اور اسٹیبلٹی چیک کرنے کے لیے 'Run Probe' دبائیں۔",
                "وائی فائی 5 GHz، بہتر سگنل اور بیک گراؤنڈ ڈاؤن لوڈز روکنے کی ہدایات پر عمل کریں۔ NET FAST گیم فائلز میں کوئی تبدیلی نہیں کرتا اور اینٹی چیٹ کے لیے 100% محفوظ ہے۔",
            ),
        ),
        ManualSection(
            id = "bonus_tasks",
            titleEn = "5. Free Bonus Keys (Easy Social Tasks)",
            titleUr = "5۔ مفت بونس کیز (آسان سوشل ٹاسکس)",
            stepsEn = listOf(
                "Open the 'Bonus' tab from the bottom navigation bar to view tasks posted by the owner (YouTube, Facebook, TikTok, Instagram, or WhatsApp).",
                "Tap 'OPEN & COMPLETE TASK' on any card to visit the channel, page, or group and subscribe or follow.",
                "Return to the Bonus tab to reveal your free reward key and tap 'CLAIM & UNLOCK PREMIUM' to activate your time-limited Premium access immediately.",
            ),
            stepsUr = listOf(
                "نیچے نیویگیشن بار سے 'Bonus' ٹیب کھولیں تاکہ اونر کی طرف سے دیے گئے آسان ٹاسکس (YouTube، Facebook، TikTok، Instagram یا WhatsApp) دیکھ سکیں۔",
                "کسی بھی ٹاسک پر 'OPEN & COMPLETE TASK' دبائیں اور متعلقہ چینل، پیج یا گروپ کو سبسکرائب یا فالو کریں۔",
                "واپس Bonus ٹیب میں آئیں جہاں آپ کی مفت کی ظاہر ہو چکی ہوگی، اور محدود وقت کے لیے پریمیم ان لاک کرنے کے لیے 'CLAIM & UNLOCK PREMIUM' دبائیں۔",
            ),
        ),
        ManualSection(
            id = "premium_keys",
            titleEn = "6. User ID, Trial Plans & Key Activation",
            titleUr = "6۔ یوزر آئی ڈی، پریمیم پلانز اور کی ایکٹیویشن",
            stepsEn = listOf(
                "Your automatic NET FAST User ID (NETFAST-XXXXXXXXXXXX) is safely stored on your device and visible in Settings.",
                "Open the 'Premium' tab to view affordable passes including the 3-Day Trial Plan (Rs 20) as well as 1 Week, 2 Weeks, 3 Weeks, 6 Weeks, and 1 Year plans.",
                "Tap 'PURCHASE' on any plan and use the WhatsApp or Gmail logo button to send your pre-filled User ID request. Once you receive a 1-time NF-XXXX-XXXX-XXXX-XXXX key, enter it under the 'Activate Key' tab.",
            ),
            stepsUr = listOf(
                "آپ کی خودکار یوزر آئی ڈی (NETFAST-XXXXXXXXXXXX) آپ کے فون میں محفوظ ہے اور سیٹنگز میں دیکھی جا سکتی ہے۔",
                "'Premium' ٹیب میں آپ 3 دن کا ٹرائل پلان (20 روپے) یا 1 ہفتہ، 2 ہفتے، 3 ہفتے، 6 ہفتے اور 1 سال کا پلان دیکھ سکتے ہیں۔",
                "کسی بھی پلان پر 'PURCHASE' دبائیں اور WhatsApp یا Gmail لوگو بٹن سے پیغام بھیجیں۔ کی (NF-XXXX-XXXX-XXXX-XXXX) ملنے کے بعد 'Activate Key' ٹیب میں جا کر ایکٹیویٹ کریں۔",
            ),
        ),
        ManualSection(
            id = "theme_voice",
            titleEn = "7. White/Dark Theme & Voice Guidance",
            titleUr = "7۔ وائٹ/ڈارک تھیم اور وائس گائیڈنس",
            stepsEn = listOf(
                "NET FAST uses the clean White Light theme by default. Toggle 'Dark Navy Theme' anytime in Settings or using the moon/sun icon at the top of Home.",
                "Enable or disable 'Voice Guidance' in Settings if you want spoken audio alerts when optimization starts, completes, or finishes speed diagnostics.",
            ),
            stepsUr = listOf(
                "NET FAST میں ڈیفالٹ تھیم سفید (White Theme) ہے۔ آپ سیٹنگز یا ہوم اسکرین کے اوپری بٹن سے کسی بھی وقت ڈارک نیوی تھیم آن یا آف کر سکتے ہیں۔",
                "اگر آپ چاہتے ہیں کہ اسپیڈ ٹیسٹ، ون ٹیپ بوسٹ اور مانیٹرنگ شروع یا مکمل ہونے پر ایپ آواز کے ذریعے بتائے تو سیٹنگز میں 'Voice Guidance' آن رکھیں۔",
            ),
        ),
    )

    fun buildPlainNarration(urdu: Boolean): String {
        return sections.joinToString(separator = " ") { sec ->
            if (urdu) {
                "${sec.titleUr}. ${sec.stepsUr.joinToString(" ")}"
            } else {
                "${sec.titleEn}. ${sec.stepsEn.joinToString(" ")}"
            }
        }
    }
}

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
            titleEn = "1. Optimize & Boost + Live Monitoring",
            titleUr = "1۔ ون ٹیپ آپٹیمائز، بوسٹ اور لائیو مانیٹرنگ",
            stepsEn = listOf(
                "Tap the large circular OPTIMIZE orb or 'Optimize & Boost' button on the Home screen to optimize your network and start live stability monitoring in one step.",
                "NET FAST inspects your Wi-Fi or Cellular link, measures baseline Ping, Jitter, Loss, Download and Upload speeds, clears stale HTTP sockets, benchmarks DNS resolvers, and displays a genuine Before vs After Report.",
                "After the boost sweep finishes, live Monitoring stays active with your fastest DNS profile and data traffic counter. Tap 'Stop' anytime on Home or inside the notification to end the session.",
            ),
            stepsUr = listOf(
                "ہوم اسکرین پر موجود بڑے گول 'OPTIMIZE' بٹن یا 'Optimize & Boost' پر ٹیپ کریں تاکہ ایک ہی بٹن سے نیٹ ورک آپٹیمائزیشن اور لائیو مانیٹرنگ شروع ہو جائے۔",
                "NET FAST آپ کے وائی فائی یا موبائل ڈیٹا کی جانچ کرتا ہے، پہلے کا پنگ، جٹر، پیکٹ لاس اور اسپیڈ ناپتا ہے، پرانے ساکٹ صاف کرتا ہے، تیز ترین DNS منتخب کرتا ہے اور حقیقی 'Before vs After Report' دکھاتا ہے۔",
                "بوسٹ مکمل ہونے کے بعد لائیو مانیٹرنگ فعال رہتی ہے جسے آپ کسی بھی وقت ہوم اسکرین یا نوٹیفکیشن میں 'Stop' دبا کر بند کر سکتے ہیں۔",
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
            titleEn = "4. PUBG, Custom Games & Optional WireGuard",
            titleUr = "4۔ PUBG، کسٹم گیمز اور آپشنل وائرگارڈ",
            stepsEn = listOf(
                "Open the 'Gaming' tab from the bottom navigation bar or tap 'PUBG Gaming Mode' on the Home screen.",
                "Choose PUBG Mobile, BGMI, Free Fire, COD Mobile, any Admin-published live game, or tap 'Add Game' to add your own custom online game server and port for latency testing.",
                "Follow the Stability Recommendations card for Wi-Fi 5 GHz, signal lock, and background download tips. Default diagnostics never modify game files and are 100% anti-cheat safe.",
                "Premium users can optionally scroll to 'Optional WireGuard Tunnel' inside Gaming Mode to import or paste a .conf profile and toggle WireGuard connectivity on or off.",
            ),
            stepsUr = listOf(
                "نیچے نیویگیشن بار سے 'Gaming' ٹیب کھولیں یا ہوم اسکرین پر 'PUBG Gaming Mode' پر ٹیپ کریں۔",
                "PUBG Mobile، BGMI، Free Fire، COD Mobile یا ایڈمن کی جانب سے شائع کردہ کوئی بھی گیم منتخب کریں، یا 'Add Game' دبا کر اپنی مرضی کی آن لائن گیم اور سرور شامل کریں۔",
                "وائی فائی 5 GHz، بہتر سگنل اور بیک گراؤنڈ ڈاؤن لوڈز روکنے کی ہدایات پر عمل کریں۔ ڈیفالٹ موڈ گیم فائلز میں کوئی تبدیلی نہیں کرتا اور اینٹی چیٹ کے لیے 100% محفوظ ہے۔",
                "پریمیم صارفین گیمنگ ٹیب میں نیچے موجود 'Optional WireGuard Tunnel' کارڈ سے اپنی .conf فائل امپورٹ یا پیسٹ کر کے وائرگارڈ کنیکٹیویٹی آن یا آف کر سکتے ہیں۔",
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

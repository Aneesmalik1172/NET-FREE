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
                "Tap the centered NET FAST logo on the Home screen to start optimization. An animated circle revolves around the logo while status changes from DISCONNECTED to OPTIMIZING and then CONNECTED.",
                "Around the center logo, 5 small circular badges display live Download (top-left), Upload (top-right), Ping (bottom-left), Jitter (bottom-center), and Packet Loss (bottom-right) metrics.",
                "After optimization completes, your connection stays monitored with the fastest DNS profile and a Before vs After Report. Tap the center logo again anytime to disconnect.",
            ),
            stepsUr = listOf(
                "ہوم اسکرین کے بیچ میں موجود NET FAST لوگو پر ٹیپ کریں۔ لوگو کے گرد اینیمیٹڈ دائرہ گھومے گا اور اسٹیٹس DISCONNECTED سے OPTIMIZING اور پھر CONNECTED میں بدل جائے گا۔",
                "لوگو کے اردگرد 5 چھوٹے گول بیجز میں ڈاؤن لوڈ (اوپر بائیں)، اپ لوڈ (اوپر دائیں)، پنگ (نیچے بائیں)، جٹر (نیچے بیچ) اور پیکٹ لاس (نیچے دائیں) نظر آتے ہیں۔",
                "آپٹیمائزیشن مکمل ہونے پر تیز ترین DNS اور Before vs After رپورٹ کے ساتھ کنکشن مانیٹر رہتا ہے۔ بند کرنے کے لیے دوبارہ بیچ والے لوگو پر ٹیپ کریں۔",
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
                "Open the 'Gaming' tab from the bottom navigation bar.",
                "Choose PUBG Mobile, BGMI, Free Fire, COD Mobile, any Admin-published live game, or tap 'Add Game' to add your own custom online game server and port for latency testing.",
                "Follow the Stability Recommendations card for Wi-Fi 5 GHz, signal lock, and background download tips. Default diagnostics never modify game files and are 100% anti-cheat safe.",
                "Premium users can optionally scroll to 'Optional WireGuard Tunnel' inside Gaming Mode to import or paste a .conf profile and toggle WireGuard connectivity on or off.",
            ),
            stepsUr = listOf(
                "نیچے نیویگیشن بار سے 'Gaming' ٹیب کھولیں۔",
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
                "Every new user receives a 7-Day Free Welcome Gift at the top of the 'Bonus' tab. Claim it right away to unlock full NET FAST Premium for 7 days.",
                "Look for the small gift badge on the Bonus button whenever a welcome gift or new owner bonus task is waiting to be claimed.",
                "Tap 'OPEN & COMPLETE TASK' on any social task (YouTube, Facebook, TikTok, Instagram, or WhatsApp), return to reveal your free reward key, and tap 'CLAIM & UNLOCK PREMIUM'.",
            ),
            stepsUr = listOf(
                "ہر نئے صارف کو 'Bonus' ٹیب کے اوپر 7 دن کا مفت ویلکم گفٹ ملتا ہے۔ اسے کلیم کر کے فوراً 7 دن کے لیے پریمیم ان لاک کریں۔",
                "جب بھی کوئی ویلکم گفٹ یا نیا ایڈمن بونس ٹاسک موجود ہو تو نیچے Bonus بٹن کے اوپر چھوٹا گفٹ لوگو نظر آئے گا۔",
                "کسی بھی سوشل ٹاسک پر 'OPEN & COMPLETE TASK' دبائیں، واپس آ کر مفت کی دیکھیں اور 'CLAIM & UNLOCK PREMIUM' پر ٹیپ کریں۔",
            ),
        ),
        ManualSection(
            id = "premium_keys",
            titleEn = "6. User ID, Trial Plans & Key Activation",
            titleUr = "6۔ یوزر آئی ڈی، پریمیم پلانز اور کی ایکٹیویشن",
            stepsEn = listOf(
                "Your automatic NET FAST User ID (NETFAST-XXXXXXXXXXXX) is safely stored on your device and visible in Settings alongside the live Premium Countdown Timer (Years, Months, Days, Hours, Minutes, Seconds).",
                "Open the 'Premium' tab to view plans starting from the 3-Day Trial Pass (Rs 20) up to 1 Year, and check your live remaining timer right next to Activate Key.",
                "When your time-limited Premium expires, Optimization stops until renewed — tap WhatsApp or Gmail logo buttons inside the dialog to request a new key, or claim available Bonus gifts.",
            ),
            stepsUr = listOf(
                "آپ کی خودکار یوزر آئی ڈی (NETFAST-XXXXXXXXXXXX) سیٹنگز میں محفوظ ہے اور اسی کے ساتھ لائیو پریمیم ٹائمر (سال، مہینے، دن، گھنٹے، منٹ اور سیکنڈ) بھی دکھایا جاتا ہے۔",
                "'Premium' ٹیب میں 3 دن کا ٹرائل پلان (20 روپے) سے 1 سال تک کے پلان دیکھیں اور 'Activate Key' کے پاس اپنا باقی وقت چیک کریں۔",
                "اگر آپ کا پریمیم وقت ختم ہو جائے تو آپٹیمائزیشن کنیکٹ نہیں ہوگی اور آپ کے سامنے WhatsApp یا Gmail بٹن آئیں گے جن سے آپ نئی کی حاصل کر سکتے ہیں۔",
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

package com.mika.ai.os

object FeatureCatalog {
    val items: Map<String, FeatureInfo> = mapOf(
        "cockpit" to FeatureInfo(
            "cockpit",
            "Dual-Wing Game Sidebar",
            "Game ke upar dono taraf futuristic glass sidebar kholta hai jisme 3D Mika, Crosshair, Audio Boost, Live Graph aur Quick Apps milte hain.",
            "Har gaming session mein ON rakho taaki bina game minimize kiye koi bhi setting 1 tap ya voice se badal sako."
        ),
        "3d_mika" to FeatureInfo(
            "3d_mika",
            "System-Wide 3D Mika Avatar",
            "Full-body 3D anime companion jo kisi bhi game ya screen par transparent float karti hai — resize, 360° rotate, baithna, mudna, dance aur voice control ke saath!",
            "Gaming ya daily use mein ON karo; mic se 'baith jao' ya 'peeche mudo' bolo aur live reactions dekho."
        ),
        "net_guard" to FeatureInfo(
            "net_guard",
            "Net Guard Local VPN Firewall",
            "Non-root local VPN jo sirf active game aur Google Play auth ko internet deta hai aur background apps ke ping spikes rokta hai.",
            "Jab BGMI/Free Fire mein ping 100ms+ spike ho tab ON karo (default safe OFF rehta hai)."
        ),
        "dnd" to FeatureInfo(
            "dnd",
            "Gaming DND Shield",
            "Match ke dauran WhatsApp/calls aur pop-up notifications ko silent karta hai taaki clutch moment par distraction na ho.",
            "Ranked ya tournament matches shuru karne se pehle ON karo."
        ),
        "pro_aim" to FeatureInfo(
            "pro_aim",
            "Pro Aim Crosshair Overlay",
            "Screen ke exact center par customizable Dot, Plus+, GT Ring ya Sniper X crosshair banata hai — touch pass-through 100% safe.",
            "BGMI hip-fire, AWM quick-scope ya Free Fire headshot alignment ke liye best hai."
        ),
        "footstep" to FeatureInfo(
            "footstep",
            "Footstep Audio Booster (+6/+12dB)",
            "Android LoudnessEnhancer se game audio ke quiet footsteps aur gunshots ko boost karta hai.",
            "Earphones/TWS lagakar BGMI/CODM khelte waqt +6dB ya +12dB par use karo."
        ),
        "vision" to FeatureInfo(
            "vision",
            "Mika Live Screen Vision",
            "MediaProjection se tumhari live gameplay screen dekhkar dark campers, low HP, ya rotation mistakes par voice coaching deti hai.",
            "Jab match mein live AI tips aur darkness filter suggestion chahiye ho tab ON karo."
        ),
        "hunt" to FeatureInfo(
            "hunt",
            "Hunt Mode Night-Vision Filter",
            "Dark corners aur bushes mein chhupe enemies ko spot karne ke liye screen par contrast-enhancing tint lagata hai.",
            "Night maps ya dark building fights mein use karo (voice se 'hunt mode on karo' bol kar bhi ON ho jayega)."
        ),
        "live_graph" to FeatureInfo(
            "live_graph",
            "Live FPS & Ping Sparkline Graph",
            "Real-time display FPS (Choreographer), network Ping ms, battery Temp °C aur Free RAM ka draggable graph game ke upar dikhata hai.",
            "Lag ya heating track karne ke liye Per-Game Profile mein Auto-ON rakho."
        ),
        "rgb_edge" to FeatureInfo(
            "rgb_edge",
            "RGB Esports Edge Glow",
            "Screen ke border par futuristic neon breathing glow frame lagata hai (100% non-touchable, zero lag).",
            "Flagship gaming phone jaisa look chahiye ho tab ON karo."
        ),
        "memory" to FeatureInfo(
            "memory",
            "Mika Long-Term Memory",
            "Tumhara naam, favorite games, sensitivity aur baatein hamesha yaad rakhti hai — app restart hone ke baad bhi!",
            "Chat mein bolo 'Yaad rakhna...' ya STUDIO -> MEM se directly add/manage karo."
        ),
        "song" to FeatureInfo(
            "song",
            "Voice Online Song Player",
            "Voice ya chat mein bolo 'sad song sunao' ya 'bhojpuri song play karo' — Mika turant YouTube/Music app mein gaana play kar degi!",
            "Chill karte waqt ya lobby wait mein seedha Mic dabakar kisi bhi song ka naam bolo."
        )
    )

    fun get(id: String): FeatureInfo =
        items[id] ?: FeatureInfo(id, id.uppercase(), "Smart Mika AI gaming utility.", "Tap to toggle or customize in Studio.")
}

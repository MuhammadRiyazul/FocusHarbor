package com.focusharbor.ui.wave

import com.focusharbor.R
import com.focusharbor.ui.theme.FocusHarborIcons
import java.util.Locale

/** The prototype's 60 ambient-sound entries and 13 one-tap sound scenes. */
internal object WaveCatalog {
    data class Sound(
        val id: String,
        val name: String,
        val category: String,
        val brief: String? = null,
    )

    data class Category(
        val id: String,
        val labelRes: Int,
        val icon: String,
    )

    data class Preset(
        val name: String,
        val description: String,
        val icon: String,
        val layers: Map<String, Int>,
    )

    data class Reciter(val id: String, val name: String, val path: String, val shortName: String)

    const val CATEGORY_ALL = "all"
    const val CATEGORY_LOVED = "loved"

    val categories = listOf(
        Category("rain", R.string.wave_cat_rain, FocusHarborIcons.WAVE_CAT_RAIN),
        Category("nature", R.string.wave_cat_nature, FocusHarborIcons.WAVE_CAT_NATURE),
        Category("animals", R.string.wave_cat_animals, FocusHarborIcons.WAVE_CAT_ANIMALS),
        Category("places", R.string.wave_cat_places, FocusHarborIcons.WAVE_CAT_PLACES),
        Category("transport", R.string.wave_cat_transport, FocusHarborIcons.WAVE_CAT_TRANSPORT),
        Category("things", R.string.wave_cat_things, FocusHarborIcons.WAVE_CAT_THINGS),
        Category("urban", R.string.wave_cat_city, FocusHarborIcons.WAVE_CAT_CITY),
        Category("noise", R.string.wave_cat_noise, FocusHarborIcons.WAVE_CAT_NOISE),
    )

    val sounds = listOf(
        // Rain (8)
        Sound("light-rain", "Light Rain", "rain"),
        Sound("heavy-rain", "Heavy Rain", "rain"),
        Sound("thunder", "Thunder", "rain"),
        Sound("rain-on-car-roof", "Rain on Car Roof", "rain"),
        Sound("rain-on-umbrella", "Rain on Umbrella", "rain"),
        Sound("rain-on-tent", "Rain on Tent", "rain"),
        Sound("rain-on-leaves", "Rain on Leaves", "rain"),
        Sound("rain-on-a-window", "Rain on Window", "rain"),
        // Nature (10)
        Sound("river", "River", "nature"),
        Sound("waves", "Waves", "nature"),
        Sound("waterfall", "Waterfall", "nature"),
        Sound("droplets", "Droplets", "nature"),
        Sound("campfire", "Campfire", "nature"),
        Sound("wind", "Wind", "nature"),
        Sound("howling-wind", "Howling Wind", "nature"),
        Sound("wind-in-trees", "Wind in Trees", "nature"),
        Sound("jungle", "Jungle", "nature"),
        Sound("walk-on-leaves", "Walk on Leaves", "nature"),
        // Animals (9)
        Sound("birds", "Birds", "animals"),
        Sound("crickets", "Crickets", "animals"),
        Sound("owl", "Owl", "animals"),
        Sound("seagulls", "Seagulls", "animals"),
        Sound("whale", "Whale", "animals"),
        Sound("cat-purring", "Cat Purring", "animals"),
        Sound("beehive", "Beehive", "animals"),
        Sound("horse-gallop", "Horse Gallop", "animals"),
        Sound("frogs", "Frog", "animals"),
        // Places (9)
        Sound("airport", "Airport", "places"),
        Sound("underwater", "Underwater", "places"),
        Sound("laboratory", "Laboratory", "places"),
        Sound("office", "Office", "places"),
        Sound("restaurant", "Restaurant", "places"),
        Sound("library", "Library", "places"),
        Sound("subway-station", "Subway Station", "places"),
        Sound("cafe", "Café", "places"),
        Sound("village-at-night", "Night Village", "places"),
        // Transport (6)
        Sound("train", "Train", "transport"),
        Sound("inside-a-train", "Inside a Train", "transport"),
        Sound("airplane", "Airplane", "transport"),
        Sound("sailboat", "Sailboat", "transport"),
        Sound("rowing-boat", "Rowing Boat", "transport"),
        Sound("submarine", "Submarine", "transport"),
        // Things (7)
        Sound("keyboard", "Keyboard", "things"),
        Sound("typewriter", "Typewriter", "things"),
        Sound("paper", "Paper", "things"),
        Sound("clock", "Clock", "things"),
        Sound("ceiling-fan", "Ceiling Fan", "things"),
        Sound("boiling-water", "Boiling Water", "things"),
        Sound("vinyl-crackle", "Vinyl Effect", "things"),
        // City / Urban (5)
        Sound("busy-street", "Busy Street", "urban"),
        Sound("traffic", "Traffic", "urban"),
        Sound("highway", "Highway", "urban"),
        Sound("road", "Road", "urban"),
        Sound("crowd", "Crowd", "urban"),
        // Noise (6)
        Sound("brown-noise", "Brown Noise", "noise", "deep and warm"),
        Sound("pink-noise", "Pink Noise", "noise", "soft, like rainfall"),
        Sound("white-noise", "White Noise", "noise", "bright, blocks voices"),
        Sound("binaural-alpha", "Binaural Alpha", "noise", "10 Hz, calm. headphones"),
        Sound("binaural-beta", "Binaural Beta", "noise", "15 Hz, alert. headphones"),
        Sound("binaural-gamma", "Binaural Gamma", "noise", "40 Hz, sharp. headphones"),
    )

    val presets = listOf(
        Preset("Deep Focus", "Brown noise and binaural alpha", "target", mapOf("brown-noise" to 55, "binaural-alpha" to 30)),
        Preset("Rainy Café", "Light rain over a quiet café", "coffee", mapOf("light-rain" to 50, "cafe" to 55)),
        Preset("Late-night Coding", "Rain on the window, keyboard, brown noise", "monitor", mapOf("rain-on-a-window" to 50, "keyboard" to 30, "brown-noise" to 30)),
        Preset("Monsoon Night", "Rain, crickets, far thunder", "cloud-rain", mapOf("rain-on-tent" to 65, "crickets" to 30, "thunder" to 30)),
        Preset("Thunderstorm", "Heavy rain, thunder, wind", "zap", mapOf("heavy-rain" to 65, "thunder" to 55, "wind" to 20)),
        Preset("Forest Walk", "Woods, river, birds", "trees", mapOf("jungle" to 60, "river" to 35, "birds" to 30)),
        Preset("Beach", "Waves, seagulls, wind", "sun", mapOf("waves" to 65, "seagulls" to 20, "wind" to 20)),
        Preset("Cozy Cabin", "Campfire, rain on the window, wind", "flame", mapOf("campfire" to 55, "rain-on-a-window" to 45, "wind" to 20)),
        Preset("Study Hall", "Library, paper, a clock", "library", mapOf("library" to 60, "paper" to 25, "clock" to 15)),
        Preset("Night Train", "Inside a train, light rain", "moon", mapOf("inside-a-train" to 60, "light-rain" to 30)),
        Preset("Garden Dawn", "Birds, beehive, wind in trees", "bird", mapOf("birds" to 45, "beehive" to 15, "wind-in-trees" to 30)),
        Preset("Riverside", "River, crickets, wind", "waves", mapOf("river" to 65, "crickets" to 20, "wind" to 22)),
        Preset("Rainy Window", "Rain on the window, light rain, keyboard", "cloud-drizzle", mapOf("rain-on-a-window" to 60, "light-rain" to 32, "keyboard" to 18)),
    )

    val surahNames = listOf(
        "Al Fatihah", "Al Baqarah", "Aal E Imran", "An Nisa", "Al Ma'idah", "Al An'am", "Al A'raf", "Al Anfal",
        "At Tawbah", "Yunus", "Hud", "Yusuf", "Ar Ra'd", "Ibrahim", "Al Hijr", "An Nahl", "Al Isra", "Al Kahf",
        "Maryam", "Ta Ha", "Al Anbiya", "Al Hajj", "Al Mu'minun", "An Nur", "Al Furqan", "Ash Shu'ara", "An Naml",
        "Al Qasas", "Al Ankabut", "Ar Rum", "Luqman", "As Sajdah", "Al Ahzab", "Saba", "Fatir", "Ya Sin", "As Saffat",
        "Sad", "Az Zumar", "Ghafir", "Fussilat", "Ash Shura", "Az Zukhruf", "Ad Dukhan", "Al Jathiyah", "Al Ahqaf",
        "Muhammad", "Al Fath", "Al Hujurat", "Qaf", "Adh Dhariyat", "At Tur", "An Najm", "Al Qamar", "Ar Rahman",
        "Al Waqi'ah", "Al Hadid", "Al Mujadilah", "Al Hashr", "Al Mumtahanah", "As Saff", "Al Jumu'ah", "Al Munafiqun",
        "At Taghabun", "At Talaq", "At Tahrim", "Al Mulk", "Al Qalam", "Al Haqqah", "Al Ma'arij", "Nuh", "Al Jinn",
        "Al Muzzammil", "Al Muddaththir", "Al Qiyamah", "Al Insan", "Al Mursalat", "An Naba", "An Nazi'at", "Abasa",
        "At Takwir", "Al Infitar", "Al Mutaffifin", "Al Inshiqaq", "Al Buruj", "At Tariq", "Al A'la", "Al Ghashiyah",
        "Al Fajr", "Al Balad", "Ash Shams", "Al Layl", "Ad Duha", "Ash Sharh", "At Tin", "Al Alaq", "Al Qadr",
        "Al Bayyinah", "Az Zalzalah", "Al Adiyat", "Al Qari'ah", "At Takathur", "Al Asr", "Al Humazah", "Al Fil",
        "Quraysh", "Al Ma'un", "Al Kawthar", "Al Kafirun", "An Nasr", "Al Masad", "Al Ikhlas", "Al Falaq", "An Nas",
    )

    val reciters = listOf(
        Reciter("alafasy", "Mishary Rashid Alafasy", "Alafasy_128kbps", "Alafasy"),
        Reciter("yasser", "Yasser Ad-Dussary", "Yasser_Ad-Dussary_128kbps", "Yasser"),
        Reciter("sudais", "Abdurrahmaan As-Sudais", "Abdurrahmaan_As-Sudais_192kbps", "Sudais"),
        Reciter("maher", "Maher Al Muaiqly", "MaherAlMuaiqly128kbps", "Maher"),
        Reciter("abdulbasitmurattal", "Abdul Basit Abdus-Samad (Murattal)", "Abdul_Basit_Murattal_192kbps", "Basit Murattal"),
        Reciter("abdulbasit", "Abdul Basit Abdus-Samad (Mujawwad)", "Abdul_Basit_Mujawwad_128kbps", "Basit Mujawwad"),
        Reciter("saud", "Saud Ash-Shuraim", "Saood_ash-Shuraym_128kbps", "Shuraim"),
        Reciter("husary", "Mahmoud Khalil Al-Husary", "Husary_128kbps", "Husary"),
        Reciter("minshawi", "Mohamed Siddiq al-Minshawi (Murattal)", "Minshawy_Murattal_128kbps", "Minshawi"),
        Reciter("hudhaify", "Ali Al-Hudhaify", "Hudhaify_128kbps", "Hudhaify"),
        Reciter("abubakr", "Abu Bakr Ash-Shaatree", "Abu_Bakr_Ash-Shaatree_128kbps", "Shaatree"),
    )

    // EveryAyah serves verse files as SSSAAA.mp3, not a single SSS.mp3 per surah.
    // Keep these counts in the same canonical order as surahNames above so a selected
    // surah is played as a continuous Media3 queue rather than a missing URL.
    private val ayahCounts = intArrayOf(
        7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135,
        112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85,
        54, 53, 89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13,
        14, 11, 11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42,
        29, 19, 36, 25, 22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11,
        11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6,
    )

    fun sound(id: String): Sound? = sounds.firstOrNull { it.id == id }

    /** Prototype rule: a non-preset mix is titled with up to three canonical sound names. */
    fun titleForLayers(layers: Map<String, Int>): String {
        val names = layers.keys.take(3).map { id -> sound(id)?.name ?: id }.toMutableList()
        if (layers.size > 3) names += "+${layers.size - 3}"
        return names.joinToString(" · ").ifBlank { "Custom mix" }.take(48)
    }

    fun quranAyahUrls(surahNumber: Int, reciterId: String): List<String> {
        val surah = surahNumber.coerceIn(1, surahNames.size)
        val reciter = reciters.firstOrNull { it.id == reciterId } ?: reciters.first()
        val surahPart = String.format(Locale.ROOT, "%03d", surah)
        return (1..ayahCounts[surah - 1]).map { ayah ->
            "https://everyayah.com/data/${reciter.path}/$surahPart${String.format(Locale.ROOT, "%03d", ayah)}.mp3"
        }
    }
}

package com.focusharbor.service.media

/**
 * Canonical remote recordings for the Wave library.
 *
 * The filenames are intentionally explicit: sound IDs must never fall back to a generic or
 * similarly named recording (for example, `thunder` maps to thunder.mp3, not heavy-rain.mp3).
 * Source: https://github.com/MuhammadRiyazul/Focus-Harbor-sound
 */
internal object WaveSoundSources {
    const val REPOSITORY_URL = "https://github.com/MuhammadRiyazul/Focus-Harbor-sound"
    private const val RAW_BASE =
        "https://raw.githubusercontent.com/MuhammadRiyazul/Focus-Harbor-sound/main/moodist-sounds/"

    private val pathsBySoundId = mapOf(
        // Rain
        "light-rain" to "rain/light-rain.mp3",
        "heavy-rain" to "rain/heavy-rain.mp3",
        "thunder" to "rain/thunder.mp3",
        "rain-on-car-roof" to "rain/rain-on-car-roof.mp3",
        "rain-on-umbrella" to "rain/rain-on-umbrella.mp3",
        "rain-on-tent" to "rain/rain-on-tent.mp3",
        "rain-on-leaves" to "rain/rain-on-leaves.mp3",
        "rain-on-a-window" to "rain/rain-on-window.mp3",
        // Nature
        "river" to "nature/river.mp3",
        "waves" to "nature/waves.mp3",
        "waterfall" to "nature/waterfall.mp3",
        "droplets" to "nature/droplets.mp3",
        "campfire" to "nature/campfire.mp3",
        "wind" to "nature/wind.mp3",
        "howling-wind" to "nature/howling-wind.mp3",
        "wind-in-trees" to "nature/wind-in-trees.mp3",
        "jungle" to "nature/jungle.mp3",
        "walk-on-leaves" to "nature/walk-on-leaves.mp3",
        // Animals
        "birds" to "animals/birds.mp3",
        "crickets" to "animals/crickets.mp3",
        "owl" to "animals/owl.mp3",
        "seagulls" to "animals/seagulls.mp3",
        "whale" to "animals/whale.mp3",
        "cat-purring" to "animals/cat-purring.mp3",
        "beehive" to "animals/beehive.mp3",
        "horse-gallop" to "animals/horse-gallop.mp3",
        "frogs" to "animals/frog.mp3",
        // Places
        "airport" to "places/airport.mp3",
        "underwater" to "places/underwater.mp3",
        "laboratory" to "places/laboratory.mp3",
        "office" to "places/office.mp3",
        "restaurant" to "places/restaurant.mp3",
        "library" to "places/library.mp3",
        "subway-station" to "places/subway-station.mp3",
        "cafe" to "places/cafe.mp3",
        "village-at-night" to "places/night-village.mp3",
        // Transport
        "train" to "transport/train.mp3",
        "inside-a-train" to "transport/inside-a-train.mp3",
        "airplane" to "transport/airplane.mp3",
        "sailboat" to "transport/sailboat.mp3",
        "rowing-boat" to "transport/rowing-boat.mp3",
        "submarine" to "transport/submarine.mp3",
        // Things
        "keyboard" to "things/keyboard.mp3",
        "typewriter" to "things/typewriter.mp3",
        "paper" to "things/paper.mp3",
        "clock" to "things/clock.mp3",
        "ceiling-fan" to "things/ceiling-fan.mp3",
        "boiling-water" to "things/boiling-water.mp3",
        "vinyl-crackle" to "things/vinyl-effect.mp3",
        // City
        "busy-street" to "city/busy-street.mp3",
        "traffic" to "city/traffic.mp3",
        "highway" to "city/highway.mp3",
        "road" to "city/road.mp3",
        "crowd" to "city/crowd.mp3",
        // Noise
        "brown-noise" to "noise/brown-noise.wav",
        "pink-noise" to "noise/pink-noise.wav",
        "white-noise" to "noise/white-noise.wav",
        "binaural-alpha" to "noise/binaural-alpha.wav",
        "binaural-beta" to "noise/binaural-beta.wav",
        "binaural-gamma" to "noise/binaural-gamma.wav",
    )

    fun urlFor(soundId: String): String? =
        pathsBySoundId[soundId]?.let { RAW_BASE + it }

    fun soundIds(): Set<String> = pathsBySoundId.keys
}

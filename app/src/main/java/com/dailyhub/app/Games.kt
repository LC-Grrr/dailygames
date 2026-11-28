package com.dailyhub.app

/**
 * The games shown in the app. To add another daily game, just add a line here.
 * Each game gets its own tab and its own persistent web view.
 */
data class Game(
    val id: String,
    val name: String,
    val emoji: String,
    val url: String,
    val accent: Long,
)

object Games {
    val ALL = listOf(
        Game("krillion", "Krillion", "🦐", "https://krillion.io/", 0xFFFF7A59),
        Game("farflung", "Farflung", "🌍", "https://farflunggame.fun/", 0xFF3FA7D6),
        Game("dailyorbs", "Daily Orbs", "🔮", "https://dailyorbs.com/", 0xFF9B5DE5),
        Game("loldle", "LoLdle", "⚔️", "https://loldle.net/", 0xFFC8AA6E),
    )
}

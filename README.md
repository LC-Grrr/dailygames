# Daily Games

An Android app that keeps your daily games in one place. Each game opens inside the app (in an embedded WebView), not as a link to the browser:

| Tab | Site |
| --- | --- |
| 🦐 Krillion | https://krillion.io/ |
| 🌍 Farflung | https://farflunggame.fun/ |
| 🔮 Daily Orbs | https://dailyorbs.com/ |
| ⚔️ LoLdle | https://loldle.net/ |

## How it works
- **Tap** a tab to switch games. Each game keeps its own page alive, so switching never loses your progress.
- **Long-press** a tab to reload that game.
- **Back** goes back inside the current game.
- A **✓** appears on a tab once you've opened that game today.
- On a new day, each game reloads its start page so you get the fresh puzzle.
- Cookies and localStorage persist, so streaks and stats survive app restarts.

## Add a game
Add one line to `app/src/main/java/com/dailyhub/app/Games.kt`:
```kotlin
Game("wordle", "Wordle", "🟩", "https://www.nytimes.com/games/wordle/index.html", 0xFF6AAA64),
```
Around 4–5 tabs fit comfortably. Past that, the tab bar should become scrollable.

## Get the APK
**GitHub (no install needed):** push this folder to a GitHub repo. The *Build APK* action runs automatically. Open the run → *Artifacts* → download `DailyGames-apk`, unzip it, and open `app-debug.apk` on your phone (allow "install unknown apps").

**Android Studio:** open the folder, let Gradle sync, then hit Run with your phone connected, or use *Build → Build APK(s)*.

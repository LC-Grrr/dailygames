# Daily Games

An Android app that keeps your daily games in one place. Each game opens inside the app (in an embedded WebView), not as a link to the browser:

| Tab | Site |
| --- | --- |
| 🦐 Krillion | https://krillion.io/ |
| 🌍 Farflung | https://farflunggame.fun/ |
| 🔮 Daily Orbs | https://dailyorbs.com/ |
| ⚔️ LoLdle | https://loldle.net/ |

## How it works
- The app opens on a **main menu** with a card for each game. **Tap** a card to play it full screen.
- A small **← arrow** floats in the corner; tap it to return to the menu, or **drag** it anywhere so it doesn't cover the game. Its position is remembered.
- Each game keeps its own page alive, so going back to the menu never loses your progress.
- **Long-press** a card to reload that game.
- The phone's **back** gesture goes back inside the game first, then to the menu.
- Cards show **✓ Played today** once you've opened that game today.
- On a new day, each game reloads its start page so you get the fresh puzzle.
- A built-in **ad blocker** (toggle at the bottom of the menu) blocks common ad/tracker networks and hides leftover ad boxes. If a game misbehaves, turn it off.
- Cookies and localStorage persist, so streaks and stats survive app restarts.

## Add a game
Add one line to `app/src/main/java/com/dailyhub/app/Games.kt`:
```kotlin
Game("wordle", "Wordle", "🟩", "https://www.nytimes.com/games/wordle/index.html", 0xFF6AAA64),
```
The menu lays cards out two per row and scrolls, so any number of games fits.

## Get the APK
**GitHub (no install needed):** push this folder to a GitHub repo. The *Build APK* action runs automatically. Open the run → *Artifacts* → download `DailyGames-apk`, unzip it, and open `app-debug.apk` on your phone (allow "install unknown apps").

**Android Studio:** open the folder, let Gradle sync, then hit Run with your phone connected, or use *Build → Build APK(s)*.

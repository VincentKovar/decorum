
<div align="center">

<img src="docs/images/gilded_salon_hero.jpg" alt="Decorum — Gilded Age Salon Card Table" width="100%" />

<br />
<br />

# ✦ D E C O R U M ✦

### *A Gilded Age Trick-Taking Card Game of Poise, Harmony & High-Society Intrigue*

[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-122620?style=for-the-badge&logo=kotlin&logoColor=D4AF37)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-122620?style=for-the-badge&logo=jetpackcompose&logoColor=D4AF37)](https://developer.android.com/compose)
[![Firebase](https://img.shields.io/badge/Firebase-Firestore_%26_Auth-122620?style=for-the-badge&logo=firebase&logoColor=D4AF37)](https://firebase.google.com/)
[![Android](https://img.shields.io/badge/Android-API_24–36-122620?style=for-the-badge&logo=android&logoColor=D4AF37)](https://developer.android.com/)

*Take your seat at the emerald baize. Declare your **Poise**, read the **Decree Suit**, chain **Harmony** plays, and outmaneuver rivals online in real time or offline against tactical clockwork Automatons.*

</div>

---

## ✦ Welcome to the Velvet Salon

**Decorum** is a native Android card game crafted with **Kotlin** and **Jetpack Compose**, steeped in candlelit Gilded Age aesthetics—deep emerald felt (`#122620`), burnished antique gold (`#D4AF37`), Playfair Display serifs, and tactile card animations.

Whether competing across live multiplayer tables backed by **Cloud Firestore** or sharpening your instincts offline against **Automaton opponents without signing in**, every round rewards calculated restraint over brute force.

---

## ✦ Key Features

| Feature | Experience |
| :--- | :--- |
| **Real-Time Multiplayer Lobbies** | Create public tables or private 6-character **Room Code** salons for **2–4 players**, with live ready-checks and seamless drop-in Automaton seat filling. |
| **Quick Matchmaking** | Jump straight into an open public seat with a single tap, or automatically host a fresh table when none are waiting. |
| **Play vs. Computer (No Sign-In)** | Launch an instant offline **2, 3, or 4-seat** match directly from the welcome screen—zero account, login, or network required. |
| **Comprehensive Card Animations** | Spring-loaded card elevation, 3D flip transitions, fan layouts, luminous active-turn highlights, and Harmony flash indicators. |
| **Turn Alert Notifications** | Android notification channel (`POST_NOTIFICATIONS` on Android 13+) alerts you with deep-link navigation the moment your turn arrives while the app is backgrounded or in another lobby. |
| **Live In-Game Salon Chat** | Slide-up **Emoji Chat Sheet** with curated gilded reaction chips (`🎭`, `✨`, `👑`, `🥂`, `🃏`, `🔥`), unread badge counters, and full emoji keyboard support. |
| **Zero-Trust Cloud Security** | Hardened `firestore.rules` validating membership, room code lookups, and gameplay state transitions—verified by an automated Firestore Emulator test suite. |

---

## ✦ Rules of the Salon

<img src="docs/images/poise_duel_owl.jpg" alt="Poise Bidding and Decree Suit" align="right" width="42%" />

Each match unfolds across **3 Rounds** using a **52-card deck** divided into four Noble Houses:

- **Velvet** `♠` &nbsp;•&nbsp; **Gilt** `♦` &nbsp;•&nbsp; **Sage** `♣` &nbsp;•&nbsp; **Slate** `♥`

### 1. The Deal & The Decree Suit
- Every player is dealt **7 cards** (`2` through `Ace`).
- One additional card is turned face-up in the center of the table, establishing the round's **Decree Suit** (trump).

### 2. Poise Bidding (`0 – 7`)
- Before the first trick, each player examines their hand and declares a **Poise Bid**—their exact forecast of how many tricks they will capture this round.

### 3. Trick Play & Harmony
- Players must **follow the Lead Suit** if able; otherwise, any card may be played.
- The highest card of the **Decree Suit** wins the trick; if no trump is played, the highest card of the **Lead Suit** wins.
- **Harmony Bonus (`+1`):** Playing a card whose **rank equals the immediately preceding card** on the table triggers *Harmony*, awarding `+1` instant Prestige regardless of who takes the trick.

### 4. Prestige Scoring

| Outcome | Prestige Points |
| :--- | :---: |
| Each trick captured | **`+1`** |
| **Exact Poise** *(tricks won == Poise bid)* | **`+4`** |
| **Zero-Bid Overtrick** *(bid `0`, won `≥ 1`)* | **`-1`** |
| **Harmony Play** *(matched previous card's rank)* | **`+1` each** |

*(Round totals are floored at `0`. Highest cumulative Prestige after Round 3 claims the Crown of Decorum.)*

<br clear="right" />

---

## ✦ Two Ways to Take a Seat

<img src="docs/images/automaton_parlor.jpg" alt="Badger and Victorian Automaton Playing Cards" align="left" width="42%" />

### Online Gilded Salons
Sign in seamlessly with **Google Sign-In via Jetpack Credential Manager** (`GetSignInWithGoogleOption`) to enter the live Salon Hub:
- **Quick Match:** Automatically joins the newest open public table or opens a fresh one.
- **Private Room Codes:** Share a 6-character code protected by private `/room_codes/{roomCode}` security rules so uninvited browsers cannot scrape private lobbies.
- **Mixed Human & Automaton Seats:** Hosts can fill empty seats with AI Automatons before dealing.

### Play vs. Computer *(No Sign-In)*
Tap **"Play vs. Computer (No Sign-In)"** on the welcome screen to choose **1, 2, or 3 Automaton opponents**:
- Runs **100% locally in memory** via `SoloGameViewModel` and `DecorumEngine`—no Firebase calls or authentication needed.
- Bots evaluate hand strength, Decree trumps, target Poise bids, and trick-winning probabilities (`computeBotBid`, `computeBotCardCode`), and even chime in when Harmony strikes.

<br clear="left" />

<img width="271" height="592" alt="Screenshot 2026-12-07 at 2 36 33 PM" src="https://github.com/user-attachments/assets/b4e8a1a1-f3f4-4818-80b5-6c6e73bc01a9" />
<img width="274" height="592" alt="Screenshot 2026-12-07 at 2 36 45 PM" src="https://github.com/user-attachments/assets/df1e66a7-cf57-4892-96bc-a521fdce0f99" />

---

## ✦ Architecture & Tech Stack

Decorum follows a reactive **MVVM** architecture with unidirectional `StateFlow` pipelines (`collectAsStateWithLifecycle`) and a pure-Kotlin rule engine shared cleanly between online Firestore matches and offline solo play.

| Layer | Technologies |
| :--- | :--- |
| **UI & Animation** | Jetpack Compose (BOM `2024.09.00`), Material Design 3, `AnimatedContent`, `animateFloatAsState`, custom `Playfair Display`, `Plus Jakarta Sans`, & `JetBrains Mono` typography |
| **Authentication** | Firebase Auth + Jetpack Credential Manager (`androidx.credentials:1.5.0`, `googleid:1.1.1`) |
| **Backend & Sync** | Cloud Firestore (BOM `35.1.0`) with real-time snapshot listeners and transactional room-code joins |
| **Rule Engine & AI** | Pure Kotlin `DecorumEngine` (`DecorumCard.kt`) powering deck dealing, legal-play validation, trump/harmony evaluation, and Automaton heuristics |
| **Notifications** | `NotificationCompat` + deep-link `PendingIntent` routing directly to the active match table |
| **Testing** | JUnit 4, Kotlin Coroutines Test, Robolectric `4.16.1`, and `@firebase/rules-unit-testing` (`firestore.test.js`) |

### Project Structure

```text
.
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── res/
│   │   ├── drawable/                  # Custom Gilded Age card back & salon banner art
│   │   ├── font/                      # Playfair Display, Plus Jakarta Sans, JetBrains Mono
│   │   └── mipmap-*/                  # Custom adaptive & legacy launcher icons
│   └── java/com/example/
│       ├── MainActivity.kt            # Edge-to-edge host, deep-link routing & turn alerts
│       ├── auth/
│       │   ├── AuthScreen.kt          # Welcome gallery, Google Sign-In & offline solo picker
│       │   └── GoogleAuthHelper.kt    # Credential Manager Google ID sign-in & sign-out
│       ├── data/
│       │   ├── DecorumRepository.kt   # Firestore matchmaking, room codes, gameplay & chat
│       │   └── FirestoreErrorHandler.kt
│       ├── model/
│       │   ├── DecorumCard.kt         # 52-card model, DecorumEngine & Automaton AI
│       │   └── FirestoreModels.kt     # UserProfile, Match & ChatMessage schemas
│       ├── notifications/
│       │   └── TurnNotificationHelper.kt
│       └── ui/
│           ├── DecorumViewModels.kt   # LobbyViewModel & MatchViewModel
│           ├── SoloGameViewModel.kt   # Zero-auth offline solo match controller
│           ├── components/            # PlayingCardView, EmojiChatSheet, RulesDialog
│           ├── screens/               # LobbyHubScreen, GameTableScreen & SoloGameScreen
│           └── theme/                 # Emerald & Burnished Gold M3 theme tokens
├── app/src/test/java/com/example/
│   └── DecorumEngineTest.kt           # Unit tests for trick, trump, Harmony & scoring logic
├── docs/images/                       # Gilded Age editorial artwork for documentation
├── firebase-blueprint.json            # Firestore collection schema blueprint
├── firestore.rules                    # Zero-trust security rules for profiles, matches & chat
└── firestore.test.js                  # Emulator security rules verification suite
```

---

## ✦ Getting Started

### Prerequisites
- **Android Studio** (or JDK 11+ with Android SDK 36 configured via `ANDROID_SDK_ROOT`)
- **Firebase Project** configured with Firestore & Google Sign-In (`app/google-services.json` and `firestore_database_id` resource) for online multiplayer

> **Note:** Offline **"Play vs. Computer (No Sign-In)"** works out of the box without configuring Google Sign-In or Firebase credentials.

### Build & Run Tests

```bash
# Build the debug APK
./gradlew assembleDebug

# Run the DecorumEngine unit test suite
./gradlew :app:testDebugUnitTest --tests "com.example.DecorumEngineTest"
```

### Verify Firestore Security Rules

Start the local Firestore emulator and run the automated rules verification suite:

```bash
firebase emulators:exec --only firestore "node --test firestore.test.js"
```

---

<div align="center">

*Crafted with Poise &middot; Emerald Baize &middot; Burnished Gold*

</div>

## Author

Made by [Vincent Kovar](https://github.com/VincentKovar).

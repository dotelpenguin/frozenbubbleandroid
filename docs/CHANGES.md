# Changes since the original Frozen Bubble for Android

This fork diverged from the original project
([videogameboy76/frozenbubbleandroid](https://github.com/videogameboy76/frozenbubbleandroid))
at its `master` branch, commit `c3ac715` "Fixed sound volume bug."
(April 2020, version 4.4, built with Eclipse/Ant for API level 12).
Everything below was added from October 2026 onwards.  To see it all in git:

    git log --oneline c3ac715..HEAD
    git diff --stat c3ac715 HEAD

Version: the original was 4.4 (code 54); Frozen Bubble HD starts again at
**1.0 (code 1)**, as a new app; 1.1 (code 2) adds AdLib (.rol) songs; 1.2 (code 3) adds the frozen
Arcade row, Pack Complete, Help & About and Stats; 1.3 (code 4) adds
the Daily Puzzle, stars, Level cleared!, Beat Pulse and the new menus; 1.4 (code 5)
adds Demo mode and Back Up / Restore; 1.5 (code 6) adds My Levels (the level
editor) and level rules; 1.6 (code 7) adds par on the board, stars in Stats,
Ludicrous, a new music engine (libopenmpt) and a same-version check for
2 player games.  The app is now
**Frozen Bubble HD**, with its own application ID,
`io.github.dotelpenguin.frozenbubblehd` (was `org.jfedor.frozenbubble`),
so it installs beside the original rather than over it.  It starts with
fresh settings and progress; the original's can't be carried over.  The
Java packages keep their original names (the Gradle `namespace`).

## Build and platform

- **Android Studio and Gradle** in place of Eclipse/Ant: Gradle Kotlin
  DSL, a version catalog (`gradle/libs.versions.toml`), Android Gradle
  Plugin 9.4, Gradle 9.6, Java 17, and the Gradle wrapper (`gradlew`).
  The standard `app/src/main` layout; the Eclipse project files are
  gone.
- **libmodplug** (the music player) is built with CMake
  (`app/src/main/cpp/CMakeLists.txt`) instead of `ndk-build`, with a
  C++17 fix.
- **Android 16**: compileSdk and targetSdk 36; minSdk 24 (Android 7.0,
  was 3.1).
- Manifest: `android:exported`, Android 12+ Bluetooth permissions
  (`BLUETOOTH_CONNECT`, asked for at run time), screen-size config
  changes, `appCategory="game"`, and the language list
  (`localeConfig`).
- **Edge to edge and full screen**: the `SystemUi` helper hides the
  system bars the modern way and pads for the cut-outs and insets that
  Android 15+ enforces.  The letterbox bars around the playfield show a
  blurred copy of the background.
- **Smooth motion**: steady frame pacing, GPU rendering (an option), and
  motion and scaling worked out at draw time, so the game is smooth on
  90/120 Hz screens.
- **Deprecated Android APIs replaced** (130 compiler warnings to none):
  settings (`Prefs`), full screen flags, Bluetooth adapter, display
  size, drawables and colours, vibration, screen transitions, sound
  effects (`SoundPool.Builder`), music (`AudioTrack.Builder`), Wi-Fi
  address and connectivity (`LocalNetwork`), the reconnect task, and the
  Back key (`BackKey`, `OnBackInvokedCallback` on Android 13+).  See
  [DEPRECATIONS.md](DEPRECATIONS.md).
- **Hardening**: music file readers trimmed, and requests from other
  apps (the old level editor intent) validated.

## Look

- **HD art** throughout, at 4x the original: bubbles (including the
  colour-blind and frozen ones), buttons, launcher, attack markers,
  backgrounds, panels, penguins, compressor, the bubble font, menu
  screens, the logo, and the score plank.  "Original Art" in Options
  switches back to the original pixels.  The tools that made them are in
  `tools/hd-art/`.
- New adaptive launcher icon, launch screen, and a single Recents card.
- **Bubble-style menus**: every menu (home screen, Options, in-game
  menu) is a set of glossy blue bubble buttons over a dimmed,
  see-through background.  Labels are short so none wrap.
- **Effects** (Options > Effects, each on or off): pop sparkles,
  falling fade, impact wobble, screen shake, shot trail, aiming guide,
  vibration.  The drawing effects need GPU Rendering.
- **Beat Pulse** (an effect, on by default): the bubbles swell gently
  together on the song's low bass hits (bass drum, deep bass notes),
  found in the sound itself, so every kind of song, AdLib too.  Timed
  as heard: shifted by the audio delay.  Off when the music is off.
  Hold Beat Pulse in Effects for its own menu: Strength (Subtle,
  Normal, Strong), Pulses (Fewer, Normal, More) and Timing (±150 ms).
  Bluetooth headphones' extra delay is allowed for automatically, and
  it starts off when Android's "Remove animations" is on.
- The pause button is at the bottom right, on the igloo (at the bottom
  left the level sign and score hid it).
- In-game score in a crisp outlined font on a wooden sign, with
  "+points" pop-ups and "COMBO xN!" flashes.

## Menus and settings

- **First start setup**: language, player name, and the Bluetooth
  permission.
- **Home screen**, in two columns: Arcade and 2 Player (Local, Vs CPU,
  Wi-Fi, Bluetooth), Puzzle and Daily Puzzle, High Scores and Help,
  Options and Exit.  A mode with a saved
  game asks to resume it or start a new one.  The phone's Back key goes
  back a page.
- **Help**: a scrolling page over a blurred home screen picture: how to
  play (with the game's buttons), each mode (stars in Puzzle, the Daily
  Puzzle), Arcade scoring, 2 Player,
  High Scores, the options, My Music, saving, and About (version,
  authors, licence, source code link) with the Credits.  Translated into
  all seven languages.
- **Options and the in-game menu** in two columns, like the home menu;
  each settings menu (Audio, Display, Controls, Gameplay, Effects,
  Language, Beat Pulse) is a panel with a row per setting: a switch for
  on/off settings, the value on the right for the others, notes in
  small text under the name.  Holding a row does its extra action
  (Beat Pulse: its own menu, with a live preview).
- **Options** (home screen): Audio (music, sound effects, My Music and
  its folder), Display (full screen, GPU rendering, original art,
  colour-blind), Controls (aim & shoot / tap to shoot / rotate & shoot,
  sensitivity), Gameplay (player name, hurry mode, 2P compressor, best
  score in game, reset progress), Effects and Language.  (Credits moved
  to Help.)
- **In-game menu**: Resume, Options, Quit.  In-game Options has the
  same groups plus High Scores, Help, and Restart Level and Choose
  Level in Puzzle (New Game in the other modes).  Options that only
  apply to a new game offer to restart it.
- **Language**: chosen in Options or follows the phone; all new text is
  translated into German, Spanish, French, Icelandic, Brazilian
  Portuguese and Simplified Chinese.
- The old phone Menu-key menu, its dialogs and other unused code and
  resources are removed.  The About screen lists the current source
  code address (GitHub).
- The Difficulty option was removed: Arcade asks for the difficulty
  when a game starts (Normal by default).

## Music

- **My Music**: choose a folder of your own `.mod`, `.xm`, `.it` or
  `.s3m` songs (Android's folder picker); the built-in songs play if it
  has none.
- **New music engine (1.6): libopenmpt** (0.8.9, BSD-3-Clause, from the
  OpenMPT project) replaces libmodplug, which is no longer maintained
  and kept getting security bugs.  More accurate playback, regular
  security releases, and My Music now plays about 65 tracker formats
  (MPTM, 669, AMF, AMS, DBM, DMF, FAR, IMF, MDL, MED, MTM, OKT, PLM,
  PSM, PTM, STM, ULT, UMX and more) besides MOD, XM, IT and S3M.  Built
  without MP3 / Vorbis decoding, so MO3 isn't listed.  4-channel MODs
  are turned down 3.5 dB to match the old loudness (libopenmpt gives
  them less headroom).  Our JNI is `cpp/openmpt_jni.cpp`; the unused
  pattern / tempo extras of the old andmodplug JNI are gone.
- **AdLib songs (1.1)**: the same folder can also hold AdLib Visual
  Composer songs (`.rol`), played on an emulated AdLib FM chip.  Each
  needs an instrument bank: `song.bnk` next to `song.rol`, or a
  `standard.bnk` in its folder, a folder above it, or anywhere in the
  music folder; songs with no bank are skipped.  Bring your own songs
  and banks.  Built with AdPlug's ROL player and the Nuked OPL3
  emulator (LGPL 2.1; see `app/src/main/cpp/adplug/README.md`).
- Songs play in a **shuffled order**, in every mode: each song once
  before any repeats, and a new shuffle each time the game starts.
  (Puzzle used to pick the song by level number, so a resumed or
  replayed level always had the same song.)
- A **next song** button, in 1 and 2 player games.
- Music loops correctly after the credits; volume follows the phone's
  media volume.
- **Makes way for other sounds** (audio focus): the music pauses for
  a phone call or alarm and carries on after it; it stops when another
  app plays music or a video (and comes back when the game resumes);
  it plays quietly under navigation prompts; and unplugging or
  disconnecting headphones stops the music and pauses the game.
- Songs are chosen and loaded on their own thread, and the music folder
  is rescanned in the background, so starting a level no longer stalls
  the game for a moment (with a big folder it could stall for a second
  or more).
- The menu music **keeps playing** in Help & About and Options (it
  used to stop each time one opened); it pauses when the app leaves
  the screen, and Credits still plays its own song.

## Puzzle

- **Choose Level**: a paged grid of level bubbles, each showing a
  preview of the level.  Tap an unlocked level to play it.  Cheat mode:
  tap a locked level 7 times quickly to unlock every level; tap the
  title 7 times to lock them again.
- **Level packs**: Original (the 100 classic levels), Easy (30),
  Medium (30), Hard (30) and Pictures (24 pixel-art levels).  The
  ◀ ▶ arrows under the title switch packs.  Each pack keeps its own progress
  and best scores.  See [LEVEL_PACKS.md](LEVEL_PACKS.md).
- Winning a level shows **Level cleared!** (instead of the old winner
  panel that waited for a tap): the stars won (popping in
  one by one), the shots, par and time, and the level's best (with
  "New best score!" when it is), then Next Level, Play Again (for more
  stars) and Quit.  After a pack's last level, Continue shows **Pack
  Complete!** (Next Pack, Play Again, Choose Level and Quit; the credits
  no longer play after the Original pack; they are in Options).
- **Reset Progress** in Options.
- Fixed: a crash after the last level of a pack.
- Choose Level shows each completed level's **best score** under its
  bubble ("14 shots"), 15 levels to a page.
- **Stars**: 1 to 3 stars per completed level, for the shots against
  the level's par (par or better: 3; up to par + 50%: 2), under each
  level in Choose Level, with the pack's total by its name.  Pars for
  the built-in packs come from `tools/levels/par.py`.  Levels already
  cleared get their stars from their best scores.
- **Par on the board**: as a Puzzle level starts, a banner shows
  "LEVEL 12 / PAR 9 / ★★★ in 9 shots or fewer" for about 2 seconds
  (it fades at once on the first shot); above the Best line, "Shots 6 /
  par 9 ★★★" counts live, its stars dimming past par and par + 50%.
  On a level with a shot limit it reads "… · 4 left" instead of a
  separate Shots left line.  Not for the Daily Puzzle (no par yet) or
  a level editor's test.  When a level opens paused (Continue, after
  Level cleared, coming back to the app before the first shot) the
  banner takes the pause panel's place with "Tap to play": one tap
  starts the level (without firing) and closes it.  Resuming a level
  part way through (Continue, back to the app) shows it too, with the
  stars still to be had and "Tap to continue".
- **Tap the sign to swap**: tapping the "1 UP" sign at the top swaps
  bubbles, like tapping the next bubble, for one-handed play.  Also
  Arcade's score sign, Vs CPU and Wi-Fi / Bluetooth games (your own
  sign); not in local 2 Player, where two people share the phone.

## My Levels and the level editor (1.5)

- **Puzzle › My Levels**: your own packs.  Switch with ◀ ▶; tap the
  name to rename or delete the pack.  Levels show as thumbnails with
  their stars; tap one to edit it, hold it to play, copy, move or
  delete it; **+** makes a new one.  New Pack, Share Pack (the pack's
  file to any app), Import (a pack file or any `levels.txt`) and Play
  Pack.  Up to 200 levels a pack.
- **Level editor**: the 10-row grid; the 8 colours and an eraser; tap or
  drag to paint; **Undo**, **Mirror** (paints both sides) and **Fill**
  (a whole patch).  **Rules**: Ceiling Drop, Max Shots, Par (Auto: your
  fewest shots in a test).  **Test** plays it on the real board (no
  scores) and comes back; **Save** won't save bubbles that would fall
  at once (they're ringed, with Remove Them).  Leaving with changes
  asks first.
- Your packs play like any pack: Choose Level lists them after the
  built-in ones, with their own progress, stars and best scores.
  Editing, moving or deleting levels keeps each level's best scores
  with it (an edited level's are cleared).
- **Level rules** in the pack format (`# level: drop=off shots=20`,
  see `docs/LEVEL_PACKS.md`): no ceiling drop, and a shot limit with
  "Shots left" on the board.
- Backups (format 2) include My Levels; restoring a 1.4 backup keeps
  the packs on the phone.  Android's own backup includes them too.

## Daily Puzzle

- **One new level a day**, the same on every phone, made on the phone
  from the date (no internet), the way the Easy, Medium and Hard packs
  are made.  Monday is easy and the week gets harder up to Sunday.
- A **Daily Puzzle** button on the home screen, with a badge on its
  corner: a yellow bubble with today's date while today's puzzle is
  waiting, a green check once it is solved.  Solving it shows the shots, the day's best and
  the **streak** (days in a row); Play Again tries for fewer shots.  A
  missed day stays missed: there is no catching up.
- Stats: puzzles solved, the current streak and the best streak.
- The Daily Puzzle button's badge (date bubble or check) always stays
  on screen: the menu is sized to the space it really has (system bars,
  cutouts, split screen) and the badge moves in if it would reach the
  edge.
- The generator (`DailyPuzzle.java`) uses its own random numbers, so a
  date gives the same level in every version: changing the generator
  changes every day's level.

## Arcade

- Asks for the difficulty when a game starts: Easy, Normal, Medium,
  Hard or Insane (4 to 8 colours).
- **Scoring**: points for every bubble cleared, more for dropped ones;
  a combo multiplier for clearing shots in a row (x1 to x3); and a
  difficulty multiplier (x1 Easy to x3 Insane).  The speed no longer
  increases.  So all difficulties share one leaderboard.
- **Live score** on a wooden sign above "1 UP".
- The "+points" that rise from cleared bubbles stay 2.4 s (was 1.2 s)
  and fade slowly at the end, so they can be read.
- **Ludicrous** difficulty (1.6), after Insane: Insane's 8 colours,
  rows come in about 18% faster, no swapping bubbles, score ×4.  The
  next bubble is frozen (the game's frozen-bubble art; colourblind
  bubbles keep their symbols); trying to swap shakes it, cracks the
  ice with a few chips and an icy clink.
- The combo multiplier stops at ×3 (5 clearing shots in a row), but
  the streak keeps counting: past ×3 the flash reads "COMBO 8 ×3!", and
  the game-over summary and Stats show the longest streak.
- The incoming row is **iced over** while it slides out of the
  compressor (it can't be hit yet) and **melts** in a quick wave when it
  joins the play field.
- **Game over summary**: the score in a big bubble, counting up, with
  the details, a NEW BEST burst and applause, and Play Again / Quit
  buttons, in place of the old high score screen.

## Demo mode

- After 30 seconds with nothing touched on the main menu, the **Expert
  CPU plays Arcade behind the menu**, dimmed, with "Demo · tap to play"
  at the top.  Any touch, key or controller input stops it (that input
  does nothing else), as does leaving the screen.
- A demo game never saves, keeps no scores, doesn't count in Stats,
  plays no sound effects and doesn't vibrate; the menu music carries on.
  The next game starts by itself 3 seconds after one ends.
- Not in Battery Saver.  Options › Gameplay › Demo Mode turns it off.

## 2 Player

- **Vs CPU** with four skill levels: Easy, Normal, Hard, Expert.
- Landscape 2 player layout and an HD 2 player background; a random
  field each game; an option for the compressor.
- Bluetooth: fixed a crash on Android 12+, a freeze when backing out,
  and busy loops; asks for the permission and explains when no phones
  are paired.
- Wi-Fi: works out the phone's address and broadcast address the
  current way, including when a phone shares its own hotspot.
- **Same version only** (1.6): Wi-Fi and Bluetooth games check that
  both phones run the same version of Frozen Bubble HD.  The waiting
  screen shows "this phone" and "other phone"; with different versions
  (or the original Frozen Bubble, whose rules differ) it says so and
  the game doesn't start.  (Protocol version 2; the app version is sent
  after the status message, which older versions ignore.)  The
  difficulty sent to the other phone is never above Insane.

## Saving and scores

- Autosave, with a **separate saved game per mode** (Puzzle, Arcade, 2
  Player).
- **High Scores** screen: a podium for the top 3 and a list to 10th,
  with tabs for Arcade (points) and Vs CPU (wins, best first: hardest
  CPU, then fewest shots, then fastest).  Scores use
  thin spaces (12 345) instead of commas.  Puzzle best scores show per
  level in Choose Level.
- **Stats** tab on High Scores: games played, time played, bubbles
  cleared and your stars (★ earned of all possible, in a gold bubble)
  in big bubbles, accuracy under them; Puzzle levels won and lost and
  each pack's progress (with a bar) and stars; Arcade games, best score, biggest
  drop and best combo; 2 Player wins and losses against the CPU, locally
  and over Wi-Fi / Bluetooth.  Only your own play counts.  Reset Stats
  clears them (scores and level progress are kept).
- The scores database gained a points column (version 2); old Arcade
  scores, which counted something different, were cleared.
- **Back Up… / Restore…** (Options › Backup, from the main menu):
  one `.fbhd` file, saved and opened with Android's file picker (no
  permissions; Restore lists only plain binary files, as Android can't
  filter by name), holding every pack's progress and stars, all best
  scores (Puzzle, Arcade, Vs CPU), Stats, the Daily Puzzle's results and
  streak, the Options and the player name.  Restore checks the file,
  asks (showing the backup's date), replaces the phone's data and
  restarts the menus.  Games in progress and the music folder stay as
  they are.
- **Android's automatic backup** keeps the same data and leaves out
  games in progress; a music folder the phone hasn't granted is ignored.
- Levels played from a **level editor** no longer save into the current
  pack's best scores (they used to, under the same level numbers,
  showing stars for levels never played), and have no par.

## Tools

- `tools/hd-art/`: scripts that made the HD art.
- `tools/levels/`: read, check, measure and generate levels, and build
  packs.

# Teamodoro: Android Platform

Technical specification for the Android mobile client.

## Project Description

Teamodoro for Android is a high-performance productivity client designed to stay synchronized with the team even under aggressive system battery optimization. It uses modern Android architectural patterns to ensure reliability.

## Core Sync Specification

The Android client implements the same algorithm as the reference web client,
[BaseSecrete/teamodoro](https://github.com/BaseSecrete/teamodoro), which defines
the cycle as a predicate over wall-clock minutes:

```js
// javascripts/teamodoro.js
inBreak: function() {
  var minutes = this.getDate().getMinutes();
  return (minutes >= 25 && minutes <= 29) || (minutes >= 55 && minutes <= 59);
}
```

That is a **30-minute cycle: 25 minutes focus, then 5 minutes break**, twice an
hour, with boundaries at `:00`, `:25`, `:30` and `:55`.

```kotlin
val position = System.currentTimeMillis().mod(30 * 60 * 1000L)
val phase = if (position < 25 * 60 * 1000L) WORK else BREAK
```

**There is no offset, no room and no server.** Because 30 divides 60 evenly, the
phase boundaries land on the same wall-clock instants for everyone, so any two
clients with a correct clock are synchronised for free. That implicit
synchronisation *is* the algorithm — anything persisted would only be something
that could drift out of agreement.

### Divergence from the reference

The reference reads local `getMinutes()`; this client takes the modulo of epoch
millis instead, which keeps the domain layer free of timezone and DST handling.
The two agree in every timezone whose UTC offset is a whole or half hour. In the
handful of 45-minute zones (Nepal, Chatham Islands) this client's boundaries sit
15 minutes away from the website's. This is deliberate; raise an issue if it
matters to you.

## Platform Features

### Background Reliability

- Foreground Service: a sticky service with a low-priority notification to keep the timer running in the background
- AlarmManager: exact triggers for transition alerts to wake the device if it enters Doze mode
- Sounds: selectable focus start and focus end sounds, chosen from the system notification-sound picker (Default and Silent included); they stay quiet under Do Not Disturb and on vibrate or silent
- Settings: the top-bar Settings dialog contains notification-sound choices and app-language selection. Language selection opens Android per-app language settings on API 33+, and an in-app picker on API 26–32.
- Focus tick: an optional quiet tick every second during focus, off by default and set on the main screen; it plays only while notifications are on, and stays quiet under Do Not Disturb and on vibrate or silent

### UI/UX

- Material 3: adaptive dynamic color that changes the system theme based on the timer phase
- Tiles: a custom Quick Settings tile to view remaining time at a glance from the notification shade
- Guide: tapping the app title opens a short guide to how the clock-aligned cycle works

## Technical Stack

| Layer | Technology |
| --- | --- |
| Language | Kotlin 2.1+ |
| UI Framework | Jetpack Compose |
| Asynchrony | Kotlin Coroutines & Flow |
| Persistence | SharedPreferences (a boolean, two sound choices and a tick toggle — see below) |
| DI | Hilt |

The durable state is whether the user has switched notifications on and which
sound they chose for focus start and focus end, and whether the optional focus
tick is on. The cycle itself is derived
from the clock and needs no storage, so there is no database, no schema
and no migration path to maintain.

## Confidentiality

Confidential Technical Document | Teamodoro Project 2026

## Software factory

Start a fresh Codex session in this trusted checkout with subagents enabled.
No Claude installation or marketplace plugin is needed. Use the same GitHub
CLI login and Git push access you use for this repository. The Android build
requires JDK 17 and the Android SDK. The scripts use Python 3 on macOS/Linux.
The repository needs the labels `factory`, `factory:needs-info` and
`factory:needs-human`.

| In Codex | Action |
| --- | --- |
| `$factory run 42` | Build or resume one open issue labeled `factory`. |
| `$factory run` | Drain the labeled queue and resume unfinished jobs. |
| `$factory status` | Show job stages, PRs and what needs your input. |
| `$factory feedback on issue 42: …` | Return an escalated job to the builder. |

Intake and specification lead to a worktree, a draft PR, the Android gate,
routed code/UI/UX/security reviews, and an approval decision. Approval marks
the PR ready; it does **not** merge. Give an explicit merge instruction for
that PR, or merge it yourself. Each round and decision is kept under
`factory/native-jobs/`. Use only one orchestrator for the queue and do not
hand a live issue between this workflow and the legacy plugin.

Model and effort defaults are in `.codex/agents/factory_*.toml`; risk-based
reviewer overrides and round limits are in `factory/native-config.json`.
Both workflows use the existing project settings and `factory/checks.sh`.
To inspect locally, run `factory/bin/job summary`. For the live board run
`python3 -m http.server 8001 --bind 127.0.0.1 --directory factory` and open
<http://127.0.0.1:8001/dashboard.html>. The board reports state and elapsed
time, not billing estimates.

The native factory tooling is adapted (2026-11-29) from
[Zazen Codes’ Software Factory v2](https://github.com/zazencodes/zazencodes-season-3/tree/main/src/software-factory-claude-code-v2).
The adapted scripts, dashboard and workflow definitions are distributed under
the upstream [GNU GPL v3](factory/REFERENCE-LICENSE).

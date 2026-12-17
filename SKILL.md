# Augustus — Project Skill File (AI Instructions)

> This is the single source of truth for the project. **Any AI working on this repository
> must read this file completely before starting any task, and must update it at the end
> of every task**, so the next AI can continue exactly where the previous one stopped.
>
> Language rule: everything written inside the files of this repository is in English;
> chat replies to the user are in Arabic.

---

## Section 1 — Project Information

| Field | Value |
| --- | --- |
| Project name | **Augustus** (Minecraft client), distributed under the name **OpenAugustus** |
| Minecraft version | **1.8.9** |
| Project type | **Version Client** — a standalone custom client distributed as a launcher "version" (a jar + a version json), not a mod |
| Target OS | **Android** |
| Launcher | **Fold Craft Launcher (FCL)** |
| Renderer | **GL4ES** (FCL translates desktop OpenGL to OpenGL ES) |
| Base | OpenAugustus b4.23.3 upstream (github.com/yxzeroo/openaugustus), deobfuscated |
| Build system | Gradle 8.14.3 wrapper; **JDK 8** compile toolchain; Gradle itself runs on JDK 17/21 |
| Release deliverables | `OpenAugustus.jar` (Android-trimmed), `OpenAugustus.json` (launcher version json), `CHANGELOG.md` (simple English changelog), source zip |

The client runs on Android through a GL translator, so **desktop-only assumptions can
crash it on the device** (see Section 4 for the GL4ES constraints learned so far).

---

## Section 2 — Fixed Rules (apply to EVERY task)

1. **GitHub direct**: all client modifications are made directly on GitHub (this
   repository, `main` branch). GitHub is the source of truth.
2. **Cloud builds only**: building the client from source to a version is done in the
   cloud on GitHub (GitHub Actions), **never locally**.
3. **Release contents**: after completing a modification task and the build, publish a
   GitHub Release containing:
   - a simple changelog in English (also uploaded as the `CHANGELOG.md` asset),
   - the built version file `OpenAugustus.jar`,
   - the version file `OpenAugustus.json`,
   - the source as a zip.
4. **Review this file** at the start of every task.
5. **Update this file** at the end of every task (the user will say what to update in
   the coming sections).
6. **Languages**: all notes and written text in files is in English; chat replies to
   the user are in Arabic.
7. **Verification feedback**: a change can be programmatically successful but
   visually or practically broken. The user tests on the real device and reports such
   issues; when told, replace the outdated information in this file with the corrected
   information. **If the user does not report a problem, consider that change
   successful.**
8. **Rule additions**: the user may add a new fixed rule or text to a section at any
   time. When told ("add fixed info" / "add this to section X"), add it exactly where
   instructed.

---

## Section 3 — Cloud Build on GitHub (how to build)

> To be filled after the first successful cloud build: the exact method, the problems
> faced and their solutions — so any future AI can build without re-learning.

*(status: first cloud build in progress — see Section 6, Task 1; will be finalized
after the build and release are published)*

---

## Section 4 — Programming Concepts (what works, problems & solutions)

> To be filled after the first completed task: how to solve problems, the project
> structure, how to add requested features (a new module, a new style, a new system),
> successful programming approaches and the solutions to the problems faced.

*(status: pending first task completion)*

---

## Section 5 — Feature Extraction (from other open-source clients)

> **Instructions for future extraction tasks**: when we extract a feature from another
> open-source client and add it to our project, record here, ordered by task:
> - the name of the client we extracted from,
> - what exactly was extracted from it,
> - the problems faced and their solutions,
> - how the logic was converted so it works identically to the original client but is
>   rebuilt natively on our project's structure (an original feature, same behavior,
>   our codebase).
>
> This section stays intentionally empty until the first extraction task begins.

*(empty — no extraction task has been started yet)*

---

## Section 6 — Changelog (detailed log of every task)

### Pre-skill history (before this file existed)

- **b4.23.3-android** — first Android adaptation of upstream OpenAugustus b4.23.3:
  removed desktop-only libraries and assets (ONNX Runtime, OpenJFX, oshi,
  jna-platform, music/GIF assets), hardened headless init, trimmed fastutil
  (112.8 → 66.7 MB). Built locally at the time (before the cloud-build rule).
- **b4.23.4-android** — fixed the GL4ES startup crash (loading screen):
  `ShaderProgram` / `ResourceShaderProgram` can no longer throw on shader
  compile/link failures; GL4ES kill switch disables the whole post-processing stack
  under GL4ES; GLSL-ES-safe roundrect shaders; fonts load lazily on the render
  thread; `staffLists` path case fix. Built locally at the time.

### Task 1 — b4.23.5: remove the Jesus module; Scaffold "God" options → "Fast"

*(source changes complete; cloud build + release in progress — this entry is finalized
after the release is published)*

- Created this `SKILL.md` file (the AI instruction framework requested by the user).
- **Deleted the Jesus module completely from the source**: the module class
  (`net.augustus.modules.movement.Jesus`), its whole sub-mode package
  (`net.augustus.modules.modes.jesus`, 10 classes: Abstract/Solid/Speed/Jump/
  Swim113/Dolphin/Intave/IntaveNew/Ignore/MotionModifier) and the registration in
  `ModuleManager` (import, field, instantiation).
- **Restored vanilla water behavior** where the module hooked into the game:
  `BlockLiquid` (water flow + liquid collision box), `EntityPlayer` and
  `EntityPlayerSP` (1.13-style swim physics), and pathfinding helpers
  (`Pathfinder`, `PathFinderDebug`, `AutoWalk`, `.path` command) no longer treat
  water as walkable.
- **Removed all Jesus config/translation entries**: module sections in
  `Default.yml` / `Preset.yml`, `movement.jesus*` / `misc.autodisable.jesus`
  translation keys in `Default.txt` / `English_New.txt`, the Jesus showcase video
  (`tests/Movement/Jesus/`) and its line in `tests/summary.txt` (count 249 → 248).
- **Scaffold — every option containing "God" renamed to "Fast"** (identical behavior,
  new names): `GodBridging` group → `FastBridging`; `GodBridge` → `FastBridge`;
  `DisableGodbridgeSafetyFeature` → `DisableFastbridgeSafetyFeature`;
  `ResetGodBridgeAfterXJumps` → `ResetFastBridgeAfterXJumps`; plus all internal
  identifiers, translation keys (`world.scaffold.fastbridge*`) and preset keys.
  Profiles saved with older versions reset these four renamed options to defaults.
- Kept **unchanged on purpose** (not the module): `assets/augustus/ChangeLog.txt`
  (historical upstream changelog — never rewritten) and the unrelated bible-verse
  comment in `shaders/trinity.frag`.
- Build/versioning: bumped `build.gradle` to `b4.23.5`, removed the machine-specific
  `org.gradle.java.installations.paths` from `gradle.properties` (cloud builds pass
  the JDK 8 path explicitly).

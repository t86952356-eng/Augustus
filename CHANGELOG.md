# OpenAugustus — Release Changelog (Android / FCL / GL4ES)

## b4.23.10 — Blink: StartCooldown for Pulse

- **New — Blink *StartCooldown***: a follow-up option of *Pulse* (the new
  option appears when *Pulse* is enabled). When *StartCooldown* is turned on,
  its control bar appears: the delay in **seconds**, 0–10, default **2**.
  - While the cooldown is running (counted from the moment Blink was
    enabled), Blink behaves completely normally — *Pulse* does not fire, only
    the blink counting happens.
  - Once the configured time has passed, *Pulse* works normally again.
  - The cooldown is a start delay only: each pulse reset does not restart it.
  - When *StartCooldown* is off, *Pulse* is active immediately (the previous
    behavior).

---

## b4.23.9 — Blink: new Pulse option

- **New — Blink *Pulse***: an alternative to *AutoDisable* with the exact same
  blink counting (the C03 move-packet counter shown in the suffix), but when
  the count reaches the set value the module is **not** disabled — instead the
  blink resets: every packet currently held (for the configured
  *PacketDirection*) is released and a fresh blink cycle starts, as if the
  module had just been turned on. The module stays enabled and keeps blinking.
  - Turn *Pulse* on and the *PulseCount* control bar appears (0–100 blink
    count, same system as *AutoDisable*; 0 = inactive). Default 10.
  - *AutoDisable* keeps its original behavior and takes priority if both
    thresholds are reached.

---

## b4.23.8 — Rise ports (Speed + Velocity modes) + NewGUI fixes (colors, multi-mode, search, themes)

- **Speed — five modes ported from the Rise client** (identical logic, mapped
  onto this project's events and settings):
  - **Watchdog** — full port with three strafe subtypes (Strafe / Low Strafe /
    NCP Strafe via the new *WatchdogType* setting): ladder-glide takeoffs,
    damage-boost/damage-strafe handling, UHC mode, friction override + full
    disabler and the applied-glide-boost ladder; eight toggle settings
    (AirStrafe, AlwaysGlideStrafe, FrictionOverride, FrictionFullDisabler,
    DamageBoost, DamageStrafe, UHCMode, AlternateMotion).
  - **Watchdog 6 Tick** — the timer-based Watchdog variant (motion is frozen
    around the boosted tick and restored afterwards, potion branches kept as in
    Rise).
  - **Polar** — sneak timer boost (*MatrixTimerBoostOnSneak*), on-ice
    multipliers and the complete air/ground strafe logic.
  - **Grim** — tight turn-collision strafing with its own *BoundingBoxSize*,
    *InPlayerSpeed*, *MoveFlyingIncrease* and *FastFall* settings; elytra take
    off sends a Via PLAYER_COMMAND packet on 1.9+.
  - **Matrix** (existing mode) — logic realigned with Rise's MatrixSpeed and
    given the shared *MatrixTimerBoostOnSneak* timer setting.
- **Velocity — three modes ported from the Rise client**:
  - **Matrix** — velocity cancelled while airborne, with the hurt-time window
    strafe corrections (self S12 only).
  - **Grim Reduce** — blink-style delay: holds outgoing velocity, transaction
    and entity-move packets for *ReduceTicks* while the gates hold (teleport
    disable ticks, air-time, ground release, target range, speed checks) and
    replays them through the vanilla handlers; optional attack restart and
    movement-aim assist while the victim is inside *Range*.
  - **Watchdog** — stack-cancels the first airborne velocity with ping-spoof
    release (velocity + transactions are held while airborne and released on
    ground/jump/air-time), the always-cancel-vertical offset-ground handling,
    and an optional backtrack that holds entity-move packets for the nearest
    target with all of Rise's release conditions.
- **NewGUI fixes (from device testing of b4.23.7)**:
  - **Multi-mode toggle fixed**: rows of multi-select settings (for example
    Velocity's mode list) now toggle individually and show the correct state —
    the renderer drives the setting's enabled-state array exactly like the
    classic GUI instead of only flipping the sub mode.
  - **Color hierarchy**: ModeSetting rows (the options that reveal the most
    settings) draw with a larger font (20) and the active theme color; every
    other setting label uses one uniform gray.
  - **Search bar separation**: the module list is clipped below the search
    bar, so rows can never scroll behind or through it.
  - **Themes redesigned + animated**: all ten palettes were reworked, and
    switching presets now fades smoothly (per-frame color lerp) instead of
    snapping.

---

## b4.23.7 — NewGUI fixes (scroll, categories, mode settings) + search + Theme

- **Scroll fixed**: the NewGUI lists now read the mouse wheel from the client's
  MouseWheelTracker — the game loop consumes `Mouse.getDWheel()` every frame
  before any screen draws, which is why the list would not move. Module lists
  and search results scroll smoothly again, and the indicator only appears when
  the content actually overflows.
- **Category switching fixed**: clicking a category in the sidebar now really
  switches the module list (before, only the highlight moved and the list stayed
  on the first category).
- **Settings of the selected mode now show up**: NewGUI refreshes the settings
  visibility cache every frame (same as the classic GUI), so the settings of the
  active mode (for example AutoEagle's Eagle / MoonWalk / Unlegit options)
  appear directly under the Mode row. Group headers are drawn in the accent
  color and their children indented, so mode sub-settings are easy to tell apart
  from the module's main settings.
- **New — search**: a search box sits at the top of the content area; typing
  filters modules by name across all categories. Clicking a category clears the
  search.
- **New — Theme category**: a "Theme" entry at the end of the sidebar opens a
  picker with ten two-color fade presets (Sunset, Ocean, Forest, Lava, Candy,
  Aurora, Mono, Gold, Cyber, Rose) that recolor the whole NewGUI (accent,
  toggles, sliders, selected pill gradient and glow). The choice is saved in
  the config; by default the NewGUI follows the client color as before.

---

## b4.23.6 — NewGUI: a new Rise style ClickGUI module

- **New module "NewGUI" in the Render category**: a second ClickGUI whose look
  was extracted from the Rise client — same panel (400×300, rounded corners),
  same left sidebar with the client name and version, same category pills, same
  fonts (Product Sans), same open/close animation (scale + fade, 300 ms in /
  100 ms out), same 200 ms category crossfade with background flash, same
  animated module rows and the same settings layout (sliders, toggles, mode
  arrows, range slider, color picker popup, text fields, keybinds, groups).
- **NewGUI settings**: *Size* (scales the whole panel, 0.70–1.40), *Shadow*
  (soft drop shadow behind the panel) and *Glow* (accent colored glow) as two
  separate on/off toggles. Shadow and Glow are drawn with layered translucent
  rounded rectangles — no shaders — so they work on GL4ES/Android.
- **No blur** is used anywhere in NewGUI (by request).
- The classic ClickGui module keeps working unchanged next to it. NewGUI does
  not use Rise icons (the bundled icon font only has a few glyphs), so the
  sidebar shows text labels instead — everything else follows Rise.
- Opening/closing NewGUI does not show a toggle notification; closing the
  screen (Escape) switches the module off automatically, like ClickGui.

---

## b4.23.5 — Removed the Jesus module; Scaffold "God" options renamed to "Fast"

- **Jesus module deleted completely**: the module class, all 10 of its sub-mode
  classes (Solid, Speed, Jump, 1.13, Dolphin, Intave, IntaveNew, Ignore,
  MotionModifier and the shared abstract base) and every reference in the game
  code are gone. Water physics hooks in `BlockLiquid`, `EntityPlayer` and
  `EntityPlayerSP` are back to pure vanilla behavior, pathfinding (Pathfinder,
  AutoWalk, the `.path` command) no longer treats liquids as walkable, and all
  Jesus entries were removed from the default configs (`Default.yml`,
  `Preset.yml`), the translation files and the test showcase.
- **Scaffold**: every option containing "God" was renamed to "Fast" — the
  *GodBridging* settings group is now *FastBridging*, *GodBridge* is now
  *FastBridge*, *DisableGodbridgeSafetyFeature* is now
  *DisableFastbridgeSafetyFeature*, and *ResetGodBridgeAfterXJumps* is now
  *ResetFastBridgeAfterXJumps*. Identical behavior, new names only. Profiles
  saved with older versions reset these four renamed options to their defaults.
- First release built fully in the cloud via GitHub Actions (see `SKILL.md`,
  Section 3).

---

# OpenAugustus b4.23.4 — Android crash fixes (GL4ES)

## b4.23.4 — Fixed the crash at the loading screen (GL4ES)

The client died while the Mojang logo was still on screen:

```
java.lang.ExceptionInInitializerError
  at net.augustus.modules.ModuleManager.<init>(ModuleManager.java:589)
  at net.augustus.Augustus.initializeClient(Augustus.java:112)
  ...
Caused by: java.lang.RuntimeException: Failed to compile fragment shader:
  No matching function for call to 'texture2D'
  at net.augustus.utils.shader.ShaderProgram.<init>
  at net.augustus.utils.render.BlurShaderRenderer.<init>
  at net.augustus.modules.render.Notifications.<clinit>
```

**Root cause:** Holy-GL4ES converts desktop GLSL 1.20 shaders to GLES, and its
converter rejects the client's blur shaders (`texture2D` calls, `gl_TexCoord`
arrays, a uniform named `texture`). Any module that compiled a shader during
startup therefore killed the whole client.

**What changed**

- `ShaderProgram` / `ResourceShaderProgram` can no longer throw on shader
  compile or link errors — a failed shader becomes a disabled program that
  binds nothing and draws nothing (no crash, no garbage quad on screen).
- **GL4ES kill switch** (`Gl4esCompat`): when the renderer is GL4ES
  (`-Dorg.lwjgl.opengl.libname` contains `gl4es`, which FCL sets), the whole
  post-processing stack is disabled — blur mask capture, Gaussian/Box/Kawase
  blur passes, the notifications blur, entity shadow blur, and the ~120
  main-menu background shaders are never compiled. This also saves the
  fullscreen framebuffers they would have allocated (dozens of MB of VRAM on
  a 2460×1080 phone screen).
- The loading screen and GUI screens fall back to the **vanilla background**
  when no menu shader is available (instead of a black screen).
- `roundrect.vert` / `roundrect.frag` were rewritten GLSL-ES-safe (custom
  `vUv` varying instead of `gl_TexCoord[0]`), so ClickGUI / HUD rounded
  rectangles still render **with** the shader where the driver accepts it;
  if it doesn't, a sharp-corner rectangle is drawn instead of nothing.
- **Fonts**: removed the background-thread (`CompletableFuture`) font
  preloading — it called OpenGL from ForkJoinPool threads with no GL context,
  producing endless `Attempt to allocate a texture to big` /
  `No context is current` spam. Fonts now load lazily on the render thread,
  which has the context.
- **StaffDetector**: default staff lists were extracted to
  `augustus/stafflists` but read from `augustus/staffLists` — on Android's
  case-sensitive filesystem that produced an empty list and a second startup
  crash (`ArrayIndexOutOfBoundsException`) hiding right behind the shader
  one. Fixed + empty-list guard.

**Verified in a real GL environment** (Xvfb + Mesa, full boot to the main
menu, both with and without the GL4ES flag):

- no `ExceptionInInitializerError`, no crash report;
- `[RoundRectShader] Shader loaded successfully!` with the new GLSL;
- zero font background-thread errors;
- class-load audit unchanged: 24,956 / 25,034 classes link (the other 76 are
  the same optional netty/log4j/jvmdg integrations as b4.23.3).

---

# OpenAugustus b4.23.3 — Android optimized build

Standalone Minecraft 1.8.9 client version (Client Version, no Forge / no
Fabric) rebuilt from the open source tree for Android launchers:
**FOLD (FCL) with the GL4ES renderer**, Java 8+ runtime (jre-legacy
recommended).

## What was removed (Android safety + size)

| Item | Why |
| --- | --- |
| ONNX Runtime (~93 MB) | no Android natives; the AI rotation feature now reports "ONNX Runtime is not available in this build" instead of crashing |
| OpenJFX (all 7 modules) | JavaFX has no Android natives — the music player is now a safe no-op |
| 33 MB of MP3 music (holiday songs, MLG / ShuffleMode tracks) | only playable through JavaFX, pure dead weight on Android |
| 24 MB of MLG meme GIFs | MLG still works (clutch, sounds), the meme overlay is gone |
| oshi + jna-platform | desktop-only system info / trash-bin APIs; CPU info now comes from the JVM |
| Discord-RPC natives (win / mac / linux-x86) | no Android build exists; the client already degrades gracefully without it |
| ~11,900 unused fastutil classes + jvmdg coverage files | reachability trim, 112.8 MB → 66.7 MB |

## Crash fixes for headless Android JVMs

- `SystemTrayNotifier` no longer throws `HeadlessException` during client
  init (it checks `SystemTray.isSupported()` and catches everything).
- Holiday startup music can no longer throw `UnsatisfiedLinkError` /
  `ExceptionInInitializerError` (JavaFX is never touched).
- `ClientFileUtil.moveToTrashOrDelete` no longer uses JNA's desktop
  trash API (plain file deletion).
- `OnnxRotationModel` catches `NoClassDefFoundError` — the KillAura AI
  setting degrades gracefully.
- The Microsoft-login JavaFX webview step is now optional reflection
  code; the account manager keeps using the local web server and device
  code flows, which work on Android.

## What still works

All modules and ClickGUI, custom fonts, cosmetics and capes, in-game
sounds (vanilla OpenAL path used by FCL), ViaVersion / ViaBackwards /
ViaRewind / ViaAprilFools, Baritone, OptiFine (bundled), TheAltening,
world downloader. Rendering is untouched and GL4ES compatible.

## Install (FOLD launcher / FCL)

1. Download `OpenAugustus.jar` and `OpenAugustus.json`.
2. Put both files into `<your minecraft folder>/versions/OpenAugustus/`.
3. In FCL select version **OpenAugustus**, renderer **GL4ES**, runtime
   **Java 8 (jre-legacy)** or newer.
4. Play. The launcher provides the Android LWJGL2 / JInput natives
   automatically (they are deliberately not bundled).

## Verification

- Compiled from source with JDK 8 (Gradle 8.14.3), all 4,477 sources.
- Class-load audit: 24,955 / 25,033 classes link; the 76 remaining are
  optional netty/log4j integrations never used by 1.8.9, plus
  LWJGL/JInput classes the launcher replaces.
- Headless smoke test boots the real client `Main → Minecraft →
  startGame → GameSettings` up to Display creation (fails only on the
  missing X server of the build sandbox, exactly like vanilla 1.8.9).
- Every class is Java 8 bytecode (version ≤ 52) except 13 log4j
  multi-release classes that are only loaded on Java 9+ runtimes.

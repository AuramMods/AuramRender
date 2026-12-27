# AuramRender

AuramRender (`auramrender`) owns Auram's FastAnim hooks, shader and renderer compatibility, model caches, startup asset repairs, particle budgets and frame diagnostics. It targets Minecraft 1.20.1, Forge 47.4.10 and Java 17.

## Installation

Install AuramRender 1.0.5 and [AuramAtmos](https://github.com/AuramMods/AuramAtmos) 1.x on **both client and server**. The entity, math, cubic sampling and crystal chest hooks also run on the server. The remaining hooks and all renderer setup run on the client. The third-party compatibility targets are optional and are not bundled.

For Auram, install [AuramCore](https://github.com/AuramMods/AuramCore) 1.0.431 and Render together. Older Core versions already contain these hooks and must not be combined with Render. Core 1.0.431 won't load without Render. Render depends on Atmos, not Core. Core connects Render's frame timings to Atmos in the same call that installs its radar permissions and biome sampler.

Keep `config/auram/fast-anim.json` unchanged. `{"enabled":true}` enables FastAnim. Missing or invalid settings leave it off. `-Dauram.staticModelCache=on` enables the static face cache, `verify` compares cached results and `off` is the default. Existing cache locations and `auram.*` properties still apply.

## Flywheel instancing with Oculus

On GLA, the main and shadow `iris_instancing` shaders use Flywheel's explicit vertex locations. Binding the terrain format as well assigns unrelated Iris inputs to the same slots and prevents both programs from linking. Other programs and native GL drivers keep their usual attribute bindings.

Oculus owns each `ShaderInstance` it creates for the compatibility bridge. Flywheel's `IrisFlwCompatGlProgram` borrows its program name. On reload, `GlObject.delete` invalidates the wrapper, but its `deleteInternal` must not delete that name a second time. Oculus closes the shader with its pipeline. Ordinary Flywheel programs still own their handles.

## Oculus shader transforms

Oculus 1.8.0 looks up a program with no active shader stage, then leaves the last stage in the cache key. Render restores the original key before Oculus inserts the transformed source into its 400-entry LRU. A shader pack or debug mode change clears the cache before the next lookup. Dimension changes still rebuild the pipeline, GL objects and world state.

Only composite, compute and ordinary vanilla transforms qualify. Sodium reads ambient occlusion settings outside the key. Oculus distinguishes vertex alpha from an equal `NEVER, 0` test by identity, so neither can share a cached result.

## Interactive Foliage

MC2 2.3.0 treats terrain redraws as foliage and light updates. With MC2 installed, Render lets Minecraft read biome packets and refresh its tint caches, but skips the final terrain redraw loop if every column has identical biomes. It compares all 64 cells per section using the old and newly decoded palettes. A changed cell, missing chunk, or in-place palette update keeps the full redraw, including neighbors.

With Sway 2.4.5 and MC2 2.3.0, a contact force can change every rendered frame. Render skips Sway's identical-state terrain redraw only for eligible plants in a nearby section after both the GPU upload and terrain mesh swap. MC2 still reads the force map for contact and recovery. During handoff, or for plants drawn by terrain, Sway retains its normal redraw.

For Lucent 1.5.5 light changes, Render coalesces the two MC2 callbacks per section and refreshes light on the render thread. Sections made entirely of flat, non-emissive vanilla grass or fern crosses retain their mesh. Render samples each plant half and patches its light coordinates through MC2's region upload only when they change. Pending world changes, mixed foliage, sublevels, different model layouts and uncommitted uploads keep MC2's full rebuild. The queue processes up to 32 sections per frame and yields after a section takes total processing past 1 ms.

When MC2 uploads foliage and asks the terrain renderer to remove its copy, Render ignores the two synchronous callbacks back into MC2 for that same section. This does not clear existing work or change the wind, interaction radius, or mesh budget. To retest, compare **Nearest foliage** in F3+Y over a full 90-second Better Snowy Biomes cycle. Then cross a chunk boundary, walk through grass, and break and replace a plant.

## Frame diagnostics

Run **`/auram gpubench`** to toggle expensive per-pass GL timers, or add `on`, `off` or `toggle`. Forge handles this command locally, including on multiplayer servers. It needs no server permission. Timers start **off**, keep recording with the HUD hidden, and stop when you turn them off, disconnect or leave the save. Profiling can lower FPS. Opening F3+Y alone does not start the timers.

In a world with no screen open, hold **F3** and press:

| Key | Action |
| --- | --- |
| Y | Show or hide the profiler. Opens on Frame. With timers off it still counts draws and dispatches while visible. |
| Left / Right | Change pages without changing the sample. Present covers pacing and Flow. World includes GC and environment work. The remaining pages break out Voxy, Bliss and light transport. |
| Up | Toggle the same session benchmark while the HUD is visible. Changing timer mode starts a new window. |
| Down | Freeze the visible window or return to live data. Collection continues behind a frozen view. |
| Home | Freeze and select the render with the most wall time excluding cap wait. Ties choose the oldest. |
| Page Up / Page Down | Step backward / forward through real renders. From the rolling view, start at the newest / oldest. Compare that frame’s percentage with the window mean. |
| Enter | Write the displayed window to `debug/auram/frames-*.json` under the game directory. The HUD shows the result. `selectedId` points into `frames` and defaults to `worstId` when no individual frame is selected. |

**Reading the numbers.** A loop runs from one `Minecraft.runTick` entry to the next. A render requires both `GameRenderer.render` and `renderLevel`. FPS is renders divided by the full elapsed window, including loops without a world draw. Flow real, generated and repeated presentations have independent rates. Presentations are counted at completion, not as extra renders. Each interval stores up to 64 events plus uncapped counts; `sourceId` links an available Flow render-start stamp to the producing frame. Missing links remain null. Worker time and presenter time are sums of completed spans observed between drains, not work necessarily requested by that frame.

The HUD updates twice per second using up to five seconds (4,096 loops). **100% is one real render interval, including cap wait.** Each row sums repeated calls in that render, divides by that same interval, then computes the mean and nearest-rank p95 of those percentages. For example, 25% cap wait leaves 75% wall time in work. Nested rows overlap. Optional scopes average only renders where observed. Tick, cap wait, limiter and supported GC counters include idle zeroes.

**Calls** counts invocations. **Valid** counts renders contributing to the mean and p95 (sorted value at `ceil(0.95 * valid)`, counting from one). The window restarts on collection or timer changes, pause/resume, world, output size or context changes and observed pipeline teardown. Exports include both percentages and raw nanoseconds; absent lane entries mean no observed activity. The renderer string and mod versions describe the client, not the server or world.

**Normal F3 / BetterF3** shows the rolling one-second mean of Minecraft’s completed GPU usage readings, counting each profile once and limiting each reading to 100%. This is Minecraft’s estimate, not a hardware utilization counter. When both F3 and the bench are active, F3 gets every third render for its whole-frame query. The other two can time individual passes. All three still record host spans and draw counts.

- **Wall less cap wait** subtracts only the union of timed `glfwWaitEventsTimeout` calls inside the FPS limiter from loop cadence. Event handling inside a wait can contribute. The enclosing limiter is shown separately. Swap, driver, queue and synchronization stalls remain in work. Render-thread CPU is a different clock; it excludes descheduled time. GC uses process-wide MXBean counter changes in millisecond resolution, not a measured pause on this thread.
- **Host spans overlap.** The game renderer includes world rendering. Voxy pipeline is the whole `VoxyRenderSystem.renderOpaque` entry, including setup, `runPipeline` and subsequent work. Its before/after rows bracket that call. The opaque pass is the MDIC renderer, not the entire entry. Plan entries count returned stage-list entries, not unique sections. Resident is the last observed geometry count. Indirect calls are observed GL submissions, not the number of GPU-visible sections. Uploads count Voxy stream allocations and requested bytes. No visibility-buffer readback is performed.
- **GL estimates** (`~`) are optional, inclusive and not additive. Elapsed queries split parent scopes around children, then include each segment once in its ancestors. They do not measure total GPU busy time. The profiler skips busy timers or a full 512-query pool and polls without waiting. Late results (over two seconds) are a subset of drops. Desktop GL exposes no portable disjoint flag; context changes discard the window. Zero or implausible durations are excluded, including active compute returning zero on GLA. Positive results can still disagree with Metal or exceed wall time. Do not sum lanes, subtract them from wall time or infer utilization.
- **Coverage.** `-` means not observed (including absent hooks); `count` means executed without timing; `n/a` means unavailable. `+` marks pending and `!` incomplete. The GL footer counts bad, pending and dropped calls for this page, including nested scopes. A render with any missing or rejected call is excluded for that lane. Check valid counts before comparing, especially for short draws. Frozen exports retain the original statuses even if a query resolves later.
- **Programs.** D/D1… and C/C1… refer to Oculus runtime `deferred` and `composite` wrapper names, not filenames included by those wrappers. The JSON contains the names and purposes. The names apply only to AuramBliss. Other fullscreen and compute hooks stay unclassified. Execution does not prove that optional effects, such as clouds or motion blur, produced pixels. LPV dispatch/draw and RF dispatch rows time host calls; the GL rows cover their enclosing stages. Dimensions are the game window and main target at world render, not every intermediate texture.

**Comparing scenes.** Keep the camera, resolution, weather, time of day, view distance, shader settings, generation, VSync and cap fixed. Let loading settle, then collect several full windows at rest and while turning. Freeze before inspecting or taking screenshots. Compare counts-only with timed windows separately. To check the limiter, repeat a light scene at a cap below its measured throughput and again without that cap. Look for increased wait and cadence, not a predicted FPS gain from subtracting a pass.

## Build and test

Run `./gradlew clean build --no-daemon` from this checkout. Gradle resolves the pinned public dependencies, runs the unit tests and reobfuscates the jars. Install **`build/libs/AuramRender-1.0.8.jar`**, not the slim jar. The production jar includes MixinExtras and MixinSquared through Forge JarJar. FastAnim's MIT notice ships in `META-INF/licenses/fastanim.txt`.

Register new hooks in `src/main/resources/mixins.auramrender.json`. Keep client hooks in `client`, and put optional class checks and bytecode adjustments in `RenderMixinPlugin`. The access transformer exposes the state used by Draconic render classification. Keep the mixin processor's refmap and shadow mappings in the production build.

For a paired build, set Core's `render_version` to match and run `./gradlew clean build reobfSmokeTestJar -x deployToModpack --no-daemon -PauramRenderDir=/path/to/AuramRender/build/libs` from Core. Its smoke mod owns the shared FastAnim target list and the model, Draconic, shader and Lucent probes. Building it does not run the game. Publish Render first, then rebuild Core without the local override before updating the pack as a pair.

# AuramRender

AuramRender (`auramrender`) owns Auram's FastAnim hooks, shader and renderer compatibility, model caches, startup asset repairs, particle budgets and frame diagnostics. It targets Minecraft 1.20.1, Forge 47.4.10 and Java 17.

## Installation

Install AuramRender 1.0.1 and [AuramAtmos](https://github.com/AuramMods/AuramAtmos) 1.x on **both client and server**. The entity, math, cubic sampling and crystal chest hooks also run on the server. The remaining hooks and all renderer setup run on the client. The third-party compatibility targets are optional and are not bundled.

For Auram, install [AuramCore](https://github.com/AuramMods/AuramCore) 1.0.431 and Render together. Older Core versions already contain these hooks and must not be combined with Render. Core 1.0.431 won't load without Render. Render depends on Atmos, not Core. Core connects Render's frame timings to Atmos in the same call that installs its radar permissions and biome sampler.

Keep `config/auram/fast-anim.json` unchanged. `{"enabled":true}` enables FastAnim. Missing or invalid settings leave it off. `-Dauram.staticModelCache=on` enables the static face cache, `verify` compares cached results and `off` is the default. Existing cache locations and `auram.*` properties still apply.

## Oculus shader transforms

Oculus 1.8.0 looks up a program with no active shader stage, then leaves the last stage in the cache key. Render restores the original key before Oculus inserts the transformed source into its 400-entry LRU. A shader pack or debug mode change clears the cache before the next lookup. Dimension changes still rebuild the pipeline, GL objects and world state.

Only composite, compute and ordinary vanilla transforms qualify. Sodium reads ambient occlusion settings outside the key. Oculus distinguishes vertex alpha from an equal `NEVER, 0` test by identity, so neither can share a cached result.

## Build and test

Run `./gradlew clean build --no-daemon` from this checkout. Gradle resolves the pinned public dependencies, runs the unit tests and reobfuscates the jars. Install **`build/libs/AuramRender-1.0.1.jar`**, not the slim jar. The production jar includes MixinExtras and MixinSquared through Forge JarJar. FastAnim's MIT notice ships in `META-INF/licenses/fastanim.txt`.

Register new hooks in `src/main/resources/mixins.auramrender.json`. Keep client hooks in `client`, and put optional class checks and bytecode adjustments in `RenderMixinPlugin`. The access transformer exposes the state used by Draconic render classification. Keep the mixin processor's refmap and shadow mappings in the production build.

For a paired build, set Core's `render_version` to match and run `./gradlew clean build reobfSmokeTestJar -x deployToModpack --no-daemon -PauramRenderDir=/path/to/AuramRender/build/libs` from Core. Its smoke mod owns the shared FastAnim target list and the model, Draconic, shader and Lucent probes. Building it does not run the game. Publish Render first, then rebuild Core without the local override before updating the pack as a pair.

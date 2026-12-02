# DroidPy Native 3D Scene Roadmap

## Product direction

DroidPy's background is a reusable native 3D scene system, not a fixed wallpaper or a collection of unrelated animations. Scene rendering must remain behind the native Compose workspace, preserve workspace opacity controls, and never intercept editor or terminal input.

## Architecture

- **Scene renderer:** Android-native OpenGL ES initially; keep scene assets, camera, lighting, materials, and render lifecycle separate from Compose screens.
- **Scene catalogue:** stable scene identifiers and metadata for selectable environments. Adding a scene should not require rewriting navigation or editor UI.
- **Time and season:** local device time and calendar drive dawn, noon, sunset, evening, night, and seasonal transitions. Manual scene/season selection overrides automatic selection.
- **Weather simulation:** wind, rain, snow, mist, clouds, water motion, and atmospheric particles are reusable systems that scenes can enable or tune.
- **Asset pipeline:** reusable low-poly-to-high-detail meshes, textures, normal maps, and level-of-detail variants. Prefer locally packaged assets with predictable offline behavior.
- **Quality manager:** adapt render scale, particle count, shadow quality, and model detail to device GPU capability, thermal state, and frame time. Pause rendering when the app is backgrounded.
- **Composition contract:** transparent scene layer behind native controls; no scene surface may cover or consume touches intended for the workspace.

## Scene roadmap

1. **Atmospheric foundation**
   - Native GPU sky, clouds, sun/moon glow, distant terrain, water shimmer, and time-of-day palette.
   - Local-time solar phase and automatic season selection.
   - Graceful shader failure behavior and lifecycle pause/resume.

2. **Botanical spring and autumn**
   - Sakura: individually modeled cupped five-petal blossoms, translucent petal materials, visible veins, branch clusters, and wind-driven falling petals with depth and rotation.
   - Maple: recognizable multi-lobed leaves with curled geometry, natural color variation, and wind-driven fall.
   - Build near/mid/far depth layers and avoid flat circular particle substitutes for foreground botanical assets.

3. **Weather and water**
   - Rain streaks with varied depth and wind direction.
   - Native water layer with multiple ripple widths, continuous drift, subtle specular shimmer, and a low fixed vertex-buffer cost.
   - Separate soft mist ribbons with slow movement and feathered shader edges; keep mist independent from water and weather so scenes can enable them separately.
   - Continue toward rain-driven surface response, wet reflections, and scene-specific water bodies.
   - Snowflakes with varied sizes and drift, mist/fog volumes or layered approximations.
   - Ocean, lake, stream, and waterfall scene modules.

4. **Environment catalogue**
   - Japanese gardens, flowering paths, forests, mountains, coastlines, city night scenes, and seasonal landscapes.
   - Night sky, stars, aurora, moonlight, and meteor events.

5. **Polish and device adaptation**
   - Smooth cross-fades between time, weather, and scene states.
   - Phone/tablet quality profiles, frame-time monitoring, reduced-motion option, and battery-aware rendering.

## Acceptance criteria

- Native editor, terminal, navigation, and dialogs always remain interactive and visually legible above the scene.
- No static screenshot or repeated flat sprite should be presented as a completed realistic 3D scene.
- Animation remains continuous without visible pauses; quality may scale down before frame pacing becomes unstable.
- Scene selection, time, and weather settings persist and restore correctly.
- Regression tests and signed Beta build must pass before requesting user device testing.
- Treat the first OpenGL atmosphere as a foundation only; realistic botanical geometry and richer scenes remain follow-up work.

# TZ Photo Edit — Update Report

## Summary of Implemented Updates

1. **Shape Builder & Pathfinder: Open Lines & Stroke-Only (Fill = None) Shapes**
   - **`PlanarShapeBuilderMath.kt`**: Added `isFillNone: Boolean = false` to `ClosedInputPoly` and updated `extractFaces` owner resolution so stroke-only (`FillType.NONE`) shapes slice the planar graph cleanly without overwriting/erasing filled shapes underneath.
   - **`VectorBooleanEngine.kt`**: Added `isOpenVectorLayer(layer, worldPath)` covering `BezierLayer` (open/unfilled), `ShapeLayer` (`BoundedShapeLabel.LINE`), open custom vector paths, and zero-area stroked shapes.
     - In `ShapeBuilderSession.create`: Open lines from Shaper Tool or Shapes no longer vanish; they are extracted with their stroke color/width as slicing & trimmable `strokeSegments`.
     - In `executeBooleanOp`: Open lines are separated and preserved intact instead of being silently dropped by Android's `Path.op`; filled shapes take template precedence over fill-none shapes.

2. **Shaper Tool: Dual Fill & Stroke Color Controls (Shape Builder Style)**
   - **`CanvasStageView.kt`**: Added `shaperActiveFillEnabled`, `shaperActiveStrokeEnabled`, `shaperActiveStrokeColor`, and `shaperActiveStrokeWidth`.
   - **`ShaperEngine.kt`**: Extended `executeShaperStroke` and `insertTemplateShape` with backward-compatible optional overrides for fill enabled, stroke enabled, stroke color, and stroke width.
   - **`VectorBooleanTools.kt`**: Replaced the single Fill Color card inside `"shape_shaper"` with side-by-side **Fill** and **Stroke** cards matching Shape Builder's design: red-slash "None" swatch, filled/ring live color dots, inline `None | Color` pills, and an inline `Stroke Width` slider (`1–40px`).

3. **Direct Selection, Curvature, Live Corner Rounding Drag Handle & Pen Tool**
   - **`VectorPathNodeEditor.kt`**: Added `LiveCornerWidget` and `computeLiveCornerWidget(...)` computing inward corner bisector geometry shared between rendering and touch handling.
   - **`CanvasStageView.kt`**: Added Live Corner widget drag state, `penDragActive`, and `onLiveCornerRadiusChanged` callback.
   - **`SelectionAndHandleOverlays.kt`**: Rendered the Adobe Illustrator-style concentric circular **Live Corner rounding widget** tucked inside selected corner anchor nodes.
   - **`StageOverlayToolTouch.kt`**:
     - **Pen Tool (`bezierActionMode == 0`)**: Tap adds a crisp sharp corner; tap-and-drag pulls symmetric Bézier tangent handles live on `BezierLayer`.
     - **Direct Selection (`bezierActionMode == 1`)**: Dragging the Live Corner widget inward smoothly rounds the corner via `VectorPathNodeEditor.roundNodeCorner`, dragging outward sharpens it back to 0%, and syncs live with the slider.
     - **Curvature Tool (`bezierActionMode == 3`)**: Tapping path segments inserts smooth Bézier curve anchor points automatically.
   - **`BezierEditTool.kt`**: Upgraded both **Bezier / Pen Tool** and **Edit Points** panels with clear **Direct Sel**, **Curvature**, and **Pen / Add** cards plus live two-way sync between the canvas Live Corner drag handle and the `corner radius (point)` slider.

4. **New Multi-Select Sub-Tool: Blend Tool (`shape_blend`)**
   - **`BlendToolEngine.kt`** *(new)*: Adobe Illustrator-style Blend Tool (`W`) engine supporting `ShapeLayer`, `BezierLayer`, `ArrowLayer`, and `TextLayer`. Interpolates position, size, rotation, opacity, fill color, stroke color/width, and corner radius with **Specified Steps (`1–48`)** and **Smooth Color** modes.
   - **`ToolsModifierStore.kt` & `BottomStripController.kt`**: Registered `"shape_blend"` alongside `"shape_builder"` for multi-selected objects.
   - **`VectorBooleanTools.kt`**: Added the interactive `"shape_blend"` panel with Steps / Smooth Color mode toggle, live preview slider, and Reset support.

## Modified / Added Files (12 Kotlin + Report)
- `engine/math/PlanarShapeBuilderMath.kt`
- `engine/vector/VectorBooleanEngine.kt`
- `engine/vector/ShaperEngine.kt`
- `engine/vector/VectorPathNodeEditor.kt`
- `engine/vector/BlendToolEngine.kt` *(new)*
- `model/ToolsModifierStore.kt`
- `ui/BottomStripController.kt`
- `ui/tools/VectorBooleanTools.kt`
- `ui/tools/bezier/BezierEditTool.kt`
- `view/CanvasStageView.kt`
- `view/stage/overlay/SelectionAndHandleOverlays.kt`
- `view/stage/gesture/StageOverlayToolTouch.kt`
- `UPDATE_REPORT.md`

## Build Fix Pass (from GitHub Actions Log #1)
- **`BlendToolEngine.kt`**: Replaced non-null `gradient = null` assignments with `gradient = a.gradient` and replaced `textSize` with `fontSize` on `TextLayer`.
- **`ShaperEngine.kt`**: Added `import com.tzerone.tzphotoedit.model.GradientFill` and replaced nullable `gradient = if (fillEnabledOverride == true) null else remembered.fillGradient` with `gradient = remembered.fillGradient ?: GradientFill()`.
- **`StageOverlayToolTouch.kt`**: Defined `val uiInvScale = 1f / (baseScale * zoom).coerceAtLeast(0.05f)` in `handleShapeNodeTouch` so Live Corner hit-testing and drag scaling compile cleanly.

## Build Fix Pass #2 (from TZ-edz-raw-log-#2.txt)
- `:app:compileDebugKotlin`, `:app:compileDebugJavaWithJavac`, and `:app:compileDebugUnitTestKotlin` already passed (256/259 unit tests green).
- Fixed all 3 remaining unit test failures in `ToolsModifierStoreTest.kt`:
  - `ToolsModifierStore.kt`: Renamed `ToolEntry("shape_blend", "blend")` to `ToolEntry("shape_blend", "blend tool")` in both `ToolArea.TEXT_SELECTED` and `ToolArea.SHAPES_SELECTED` to eliminate the label collision with `layer_blend` (`"blend"`).
  - `BottomStripController.kt`: Updated the hardcoded `"shape_blend"` fallback strip label from `"blend"` to `"blend tool"` for consistency.
  - `ToolsModifierStoreTest.kt`: Updated canonical order expectations for `TEXT_SELECTED` and `SHAPES_SELECTED`, added ordering check for `shape_blend` right after `shape_builder`, verified `imageTools` excludes `shape_blend`, and shifted `vector_path` / `rotate_copy` index assertions by +1 (`sbIdx + 2`, `sbIdx + 3`).

## Live Linked Mirror Tool Upgrade (v4)
- **Bidirectional Real-Time Transform Sync (`MirrorAndVectorPaintEngine.kt`, `MainActivityStageAndBars.kt`)**:
  - Added deterministic mirror pairing (`__mir` ID suffix, plus Vector Paint `_a`/`_b` and legacy `Mirror Group` base-name fallback).
  - Added `syncMirrorTransform(project, updatedLayer, mirrorAxisX)` to mirror position (`x = 2*axisX - x`, `y`), size (`width`, `height`), rotation (`-rotation`), `rotX`/`-rotY`, opacity, corner radius/radii/enabled (horizontally swapped), fill/color/gradient/stroke/shapeLabel/hidden, and horizontally flipped `customVectorPath` (`mirrorSerializedVectorPathHorizontally`).
  - Wired into `CanvasStageView.onLayerTransform` whenever `mirrorEnabled` is active, working bidirectionally (moving/resizing/rotating either main or mirror updates the twin live).
- **Direct Axis Drag Live Sync (`CanvasStageView.kt`, `StageTouchRouter.kt`, `MainActivityStageAndBars.kt`)**:
  - Added `onMirrorAxisChanged` callback fired when dragging the vertical dashed mirror line on canvas; `syncMirrorAxisChange` now updates both new (`__mir`, `_b`) and legacy `(Mirror)`/`(R)` copies live.
- **Individual Selection Inside Mirror Group (`LayerDrawerTreeAndPresets.kt`)**:
  - Tapping a shape inside `"Mirror Group"` selects that single shape instead of locking the entire group together as a multi-selection, so either side can be grabbed, moved, or resized freely while the twin follows.
- **Consistent Mirror Pairing Across All Creation Paths**:
  - `MainActivityProjectAndShare.kt` (`openShapeFromPickerImpl` & `addLayerImpl`): enabled `autoGroup = true` and tracked `mirrorGroupId`.
  - `VectorBooleanTools.kt` (Shaper Tool): enabled `autoGroup = true` and `mergeCenter = false` when Mirror is ON so every drawn Shaper shape creates a live-linked symmetrical pair.
  - `MirrorAndPaintTools.kt` ("Mirror Selected Shape"): enabled `autoGroup = true` and tracked `mirrorGroupId`.
- **Unit Tests**:
  - Added `app/src/test/java/com/tzerone/tzphotoedit/engine/MirrorLiveSyncTest.kt` (5 tests covering ID pairing, bidirectional move/resize/rotate, `customVectorPath` flip & corner radii swap, axis shifting, and legacy fallback).

## Mirror Guide Line Toggle Glitch Fix (v5)
- `StageCanvasDrawPass.kt`: Changed `if (mirrorEnabled || toolMode == StageToolMode.MIRROR)` to `if (mirrorEnabled)` so the vertical dashed mirror guide line and its drag handles appear strictly when the Mirror toggle is Enabled and disappear immediately when Disabled (no extra click needed).
- `StageTouchRouter.kt`: Guarded mirror-axis drag hit-testing with `mirrorEnabled && ...` so touching the center while Mirror is Disabled cannot grab a hidden axis line.
- `MirrorAndPaintTools.kt`: Cleared `mirrorDraggingAxis = false` when toggling Mirror OFF.

## Shape Builder Sharp Stroke Fix (v6)
- `StageOverlayRenderer.kt`: Added dedicated `sbShapeStrokePaint` defaulting to `Paint.Cap.BUTT`, `Paint.Join.MITER`, and `strokeMiter = 4f`.
- `WarpCutoutAndArtboardOverlays.kt`: Replaced `sbTrailPaint` (which hardcoded `ROUND` cap/join) with `sbShapeStrokePaint` for both Shape Builder cell strokes and open-line stroke segments, honoring each layer's exact `StrokeConfig` (`capStyle`, `joinStyle`, `miterLimit`) so sharp corners and endpoints remain crisp and never turn rounded. Kept `sbTrailPaint` exclusively for the finger drag trail.

## Adobe Illustrator Direct Selection Live Corners Upgrade (v7)
- Analyzed reference video `381356.mp4` frame by frame and upgraded the Edit Points / Direct Selection Live Corner system to match Adobe Illustrator's exact workflow:
  - **All 4+ Sharp Corner Widgets Visible Simultaneously** (`VectorPathNodeEditor.computeAllLiveCornerWidgets`, `SelectionAndHandleOverlays.kt`): Concentric white-and-blue circular Live Corner widgets appear inside every sharp corner of `RECT`, polygons, stars, triangles, Shaper, and `CUSTOM_PATH` shapes at once.
  - **All Corners vs. Single Corner Mode** (`StageOverlayToolTouch.kt`, `CanvasStageView.kt`, `BezierEditTool.kt`):
    - Dragging any corner widget in **All Corners** mode rounds/sharpens all corners symmetrically together.
    - Single-tapping a corner widget switches to **Single Corner** mode (blue outer ring + corner arc highlight) so dragging rounds/sharpens **only that single corner** independently.
    - Double-tapping a corner widget toggles between `0 px` (sharp) and max radius (pill).
    - Tapping empty space returns to **All Corners** mode.
  - **100% Lossless, Reversible Rounding**: Switched Live Corner dragging and the `corner radius` slider from destructive node baking to parametric `ShapeLayer.cornerRadii` (`[TL, TR, BR, BL]`), and skipped `applySubpathsAndRecomputeBounds` on `ACTION_UP` for `activeBezierPart == 4`. You can drag inward to max radius and back out to `0 px` sharp infinitely.
  - **Floating Live Radius Pill Tooltip** (`SelectionAndHandleOverlays.kt`): Renders a live `R: XX.X px` pill beside the dragged widget and flashes a bright blue corner arc at the maximum radius limit.

## Adobe Illustrator Blend Tool (W) Upgrade (v8)
- Analyzed reference video `381357.mp4` frame by frame and upgraded Blend Tool to match Adobe Illustrator's full Blend Options dialog:
  - `BlendToolEngine.kt`:
    - Added all 3 spacing modes: **`SMOOTH_COLOR`**, **`SPECIFIED_STEPS`** (`1–200`), and **`SPECIFIED_DISTANCE`** (`2–500px`).
    - Added **`BlendOrientation`**: `ALIGN_TO_PAGE` vs `ALIGN_TO_PATH` (rotates intermediate steps along the spine angle).
    - Added **`reverseSpine`** stacking reversal.
    - Tuned `computeSmoothColorSteps` for vibrant purple-to-red transitions matching Illustrator (`dist / 6.5f`, clamped `8..96`).
  - `VectorBooleanTools.kt` (`"shape_blend"`):
    - Upgraded UI with 3 mode cards (`Smooth Color` | `Steps` | `Distance`), quick preset chips (`8`, `12`, `16`, `20`, `32`), live `Steps` (`1–200`) & `Distance` (`4–300px`) sliders, and `Align to Page / Align to Path` + `Reverse Spine` toggles with real-time canvas preview and atomic Undo.
  - Added `BlendToolEngineTest.kt` (3 JVM unit tests).

## Adobe Illustrator Shape Builder Upgrade — No-Color Stroke Support & Mesh Highlight (v9)
- Analyzed reference video `381360.mp4` frame by frame and upgraded Shape Builder (`Shift+M` parity):
  - **`StageOverlayRenderer.kt`**: Added cached `getShapeBuilderMeshPaint(...)` (`BitmapShader` dotted mesh pattern) matching Adobe Illustrator's hover/drag highlight mesh.
  - **`WarpCutoutAndArtboardOverlays.kt`**:
    - Highlighted cells in Merge / Subtract / Cut modes now render with Illustrator's dotted mesh + accent outline.
    - **No-color / zero-width slicing lines** (`alpha == 0` or `strokeWidth <= 0f`) stay clearly visible inside Shape Builder as crisp `#2F6BFF` blue hairline guides with endpoint dots so users can cut/delete dangling line ends and merge cells across them effortlessly.
  - **`VectorBooleanEngine.kt`**:
    - Preserved true no-color stroke state (`Color.TRANSPARENT`, `0f`) for open slicing lines instead of substituting hidden fill colors.
    - Preserved original `joinStyle`/`capStyle` (defaulting to sharp `MITER`/`BUTT`) on committed visible trimmed lines, and excluded leftover invisible no-color guides on commit.

## Mirror Tool Pro Live Sync Upgrade (v12)
- **Full Real-Time Property & Effect Mirroring (`MirrorAndVectorPaintEngine.kt`, `MainActivity.kt`)**:
  - Upgraded `syncMirrorTransform(...)` to mirror ALL `ShapeLayer` properties and effects bidirectionally when Mirror is enabled: `blendMode`, `textureUri`/scale/offset/rotation/opacity/tile/fit/`textureFlipX` (flipped)/flipY/brightness/contrast/saturation/blendMode, `materialEnabled`, `stroke`, `shadow` (mirrored `offsetX`), `innerShadow` (mirrored `offsetX`), `emboss`, `threeD`, `threeDShadow`, `shining`, `glow`, `relight`, `rimLight`, `colorGrading`, `maskEnabled`/`maskInvert`/`maskPoints`/`shapeMask`, `boxPadding`, `perspectiveEnabled`/`perspectivePoints`, `gradientCrop`, `reflection`, `realisticShadow`, `radialRepeat`, `fillType`, `colorEnabled`, `color`, `fillOpacity`, `gradient`, `cornerRadius`/`cornerRadii`/`cornerEnabled`/`cornerLocked`, and `customVectorPath`.
  - Wired `syncMirrorTransform(...)` into `MainActivity.kt` `updateSelectedLayerLive` so every tool panel edit mirrors live to the partner strictly when `mirrorEnabled == true` (and never when disabled).
- **Mirror-Linked Copy / Duplicate (Own Dedicated Group Per Pair)**:
  - Added `MirrorAndVectorPaintEngine.duplicateWithMirrorPair(...)`.
  - Wired into `MainActivityLayerActions.kt` (`duplicateSelectedLayerImpl`, `duplicateMultiSelectedLayersImpl`), `LayersAdapterBinder.kt`, and `LayersFooterSetup.kt` so copying/duplicating either side while Mirror is enabled also copies its twin symmetrically into a **new dedicated single `"Mirror Group"`** (deduplicating pairs in multi-select).
- **Mirror-Linked Delete + Empty Group Cleanup**:
  - Upgraded `syncMirrorDelete(...)` and added `syncMirrorDeleteMultiple(...)` to atomically delete both sides and prune empty `"Mirror Group"` containers via `MultiSelectAndArtboardMath.pruneEmptyFolders`.
  - Wired into `MainActivityLayerActions.kt` (`performDeleteLayerImpl`, `deleteMultiSelectedLayersImpl`) and `LayersBatchAndFolderActions.kt` (`confirmAndDeleteLayersImpl`), gated strictly on `mirrorEnabled == true`.
- **One Single Group Per New Shape Pair**:
  - Updated `MainActivityProjectAndShare.kt` (`openShapeFromPickerImpl`, `addLayerImpl`), `VectorBooleanTools.kt` (Shaper Tool), and `MirrorAndPaintTools.kt` ("Mirror Selected Shape") to pass `preferredGroupId = null` so every newly created shape + its mirror gets its own individual collapsible `"Mirror Group"`.
  - Added unit tests in `MirrorLiveSyncTest.kt` for full effect syncing, pair duplication into separate groups, and paired deletion with group pruning.

## Edit Points / Direct Selection Live Corner Lag & Double-Tap Fix (v13)
- **Eliminated Drag Lag, Shaking & Crash Risk (`StageOverlayToolTouch.kt`, `BezierEditTool.kt`, `StageOverlayRenderer.kt`, `SelectionAndHandleOverlays.kt`)**:
  - Removed `onLiveCornerModeChanged` invocation from `ACTION_MOVE` (previously caused `rebuildShapeNodePills()` to call `removeAllViews()` and re-inflate all toolbar cards 60–120 times per second during corner drags).
  - Guarded `onLiveCornerModeChanged` inside `BezierEditTool.kt` so pills only rebuild when `allCorners` or `selectedCornerIdx` actually changes, and throttled `onLiveCornerRadiusChanged` slider sync strictly to integer percentage changes.
  - Enabled `RenderCacheManager.setInteractiveDrag(true)` during Live Corner drags and skipped redundant `onLayerTransform` updates when radius change is `< 0.15f px`.
  - Replaced all per-frame `Paint`, `RectF`, and `String.format` allocations inside `SelectionAndHandleOverlays.kt` with cached reusable fields (`lcArcPaint`, `lcPillTextPaint`, `lcPillBgPaint`, `lcPillBorderPaint`, `tempLcPillRect`) on `StageOverlayRenderer`.
- **Clean Single-Corner Selection & Double-Tap Fix (`StageOverlayToolTouch.kt`)**:
  - Removed the unwanted double-tap `0 px <-> maxR` jump/toggle.
  - Single-tapping or double-tapping any corner widget cleanly selects just that single corner (`liveCornerAllMode = false`, `liveCornerSelectedIdx = tappedIdx`) without changing radius or switching modes.
  - In single-corner mode, dragging any corner widget strictly isolates rounding to that corner and preserves every other corner's radius (never silently resetting previously rounded corners). Use the manual **All Corners** button (or tap empty space) to return to all-corners mode.

## Edit Points Touch Priority & Clean Shape UI Upgrade (v14)
- **Vertex / Main Point Touch Priority (`StageOverlayToolTouch.kt`)**:
  - Reordered `handleShapeNodeTouch` so main anchor/vertex/handle hits (`hitTestNodeOrHandle` / 3D projected) are checked **first** before Live Corner rounding widgets.
  - Tightened Live Corner hit radius (`minOf(hitThresh, 22f * uiInvScale)`) and nudged the offset slightly inward (`30f * uiInvScale`) so touching a main point never accidentally selects the corner-rounding circle.
- **Clean Edit Points Panel (`BezierEditTool.kt`)**:
  - Removed redundant `stroke width` slider and `Fill Color` section from Edit Points so users have a clutter-free panel focused strictly on point editing and `corner radius` (using the dedicated Stroke & Color tools for styling).
- **Clean Shape Edit Fill Selector (`ShapeAndArrowTools.kt`)**:
  - Replaced the inline Color/Gradient picker inside Shape Edit (`pick_shape`) with two clean dedicated pill buttons: **`No Color`** and **`Color`** (defaulting to white when restored from transparent), keeping the standalone Color & Gradient tools completely untouched.

## Symmetrical Color Swatches, Paint Tool Cleanup & Gradient Presets Order (v15)
- **Symmetrical Edge-to-Edge 7-Swatch Shades / Tints / Tones Rows (`ColorGradientSectionBuilders.kt`, `FillSheetTool.kt`)**:
  - Upgraded all 3 Shades/Tints/Tones swatch rows from fixed `dp(34) x dp(30)` tiles to equal-weight responsive tiles (`LinearLayout.LayoutParams(0, dp(36), 1f)`) with zero outer margins on first/last swatches and uniform `dp(2)` inner gaps so all 7 swatches fill symmetrically edge-to-edge across every color system in the app.
- **Removed Unnecessary `'Keep Selected'` Toggle (`MirrorAndPaintTools.kt`)**:
  - Removed the redundant `Keep Selected` switch row from the Vector Paint tool panel for a cleaner, faster UI.
- **Gradient Preset Templates Reorder & Cleanup (`AppDefaults.kt`)**:
  - Removed the last 3 gradients (`#d1dce3 -> #7b888f` horizontal radial, `#203556 -> #131c2e` horizontal radial, and `Color.TRANSPARENT -> Color.BLACK`).
  - Moved the two featured gradients before them to the very front across every gradient picker/color system in the app: **Ash / Light Gray** (`#d1dce3 -> #7b888f`) at index 0 and **Deep Blue / Dark Blue** (`#203556 -> #131c2e`) at index 1.

## v16 — Fix Unit Test Assertion for Updated Gradient Count
- Updated `app/src/test/java/com/tzerone/tzphotoedit/model/AssetsAndDrawablesTest.kt:129` from `assertEquals(20, AppDefaults.defaultGradients.size)` to `assertEquals(17, AppDefaults.defaultGradients.size)` to match the v15 removal of 3 legacy gradients.

## v17 — Fix Invisible Shades/Tints/Tones Swatches & Remove Redundant Inline Stroke Color Picker
- `ColorGradientSectionBuilders.kt` (both panels) & `FillSheetTool.kt`: Removed `HorizontalScrollView` (`toneSwatchScroll`) wrapping `toneSwatchRow` so the 7 equal-weight (`0dp, weight=1f`) color boxes no longer collapse to 0px width; attached `toneSwatchRow` directly to `toneCard` with `MATCH_PARENT` and `weightSum = 7f` so all 7 swatches render edge-to-edge symmetrically.
- `ShapeAndArrowTools.kt`: Replaced the redundant inline `shape_inline_stroke` `addUnifiedColorSection` with clean **`[No Color]` | `[Color]`** pill buttons matching the Fill section (dedicated Stroke tool handles hues & gradients).
- Retains v16 fix (`AssetsAndDrawablesTest.kt:129` `assertEquals(17, AppDefaults.defaultGradients.size)`) and all v12–v15 updates.

## v18 — Edit Points Touch Padding & Separation, Single Line Drag Padding, Rotate Handle Distance & Blend Auto-Group
- **Edit Points Live Corner Separation & Touch Padding (`VectorPathNodeEditor.kt`, `SelectionAndHandleOverlays.kt`, `StageOverlayToolTouch.kt`, `CanvasStageView.kt`)**:
  - Defined shared constants `LIVE_CORNER_MIN_OFFSET_PX = 48f` and `LIVE_CORNER_HIT_RADIUS_PX = 38f` so rendered widgets and touch hit zones match 100%.
  - Moved Live Corner rounding widgets farther inward from corner anchor nodes (48px vs 26–30px) with larger visual radius (`11f * invScale`) and generous invisible touch padding (`max(38f * uiInvScale, 34f)`).
  - Updated `handleShapeNodeTouchImpl` to evaluate both anchor/handle and Live Corner distances (including 3D-projected shapes) and pick whichever center is closer, preventing either control from stealing touches meant for the other.
  - Switched Live Corner dragging to relative delta tracking (`liveCornerDragStartRadius + (proj - liveCornerDragStartProj)`) to eliminate any jump, shake, or lag on grab/drag.
  - Upgraded `BezierLayer` touch threshold to zoom-aware `max(44f * uiInvScale, 36f)`.
- **Single Line Default Invisible Touch Padding (`StageBoundsAndHitTest.kt`)**:
  - Applied generous built-in invisible touch padding (`max(pad + strokeHalf, 36f / baseScale)`) for `BoundedShapeLabel.LINE` and thin `ShapeLayer`/`ArrowLayer` layers inside `isPointNearLayerImpl`, making single lines effortless to select and drag without triggering marquee/multi-select.
- **Rotate Handle Distance & Touch Target (`LayerTransformMath.kt`, `SelectionAndHandleOverlays.kt`, `LayerTransformMathTest.kt`)**:
  - Moved the bottom-left curved rotation arc farther outward from `(-hw - 16, hh + 16)` / `arcR = 23f` to `(-hw - 28, hh + 28)` / `arcR = 40f` with a bolder visible stroke and larger invisible touch radius (`rotateHitR = 76f * invScale`).
  - Updated `LayerTransformMathTest.kt` to match the new outward rotation handle center.
- **Blend Tool Auto-Group (`BlendToolEngine.kt`, `BlendToolEngineTest.kt`)**:
  - `BlendToolEngine.generateBlend(...)` now automatically creates a collapsed `LayerGroup(name = "Blend Group", kind = LayerContainerKind.GROUP)` and assigns both the source layers and all generated intermediate blend steps to it so the entire blend moves and behaves as a single group layer.
  - Added unit test assertions in `BlendToolEngineTest.kt` verifying automatic group creation and membership.

## v19 — Global Slider <-> Manual Input Live Sync, Split Grid Line Refactor & Shape Builder Single-Line Cut Cleanup
- **Global Slider <-> Manual Value Bidirectional Sync (`ToolPanelShell.kt`, `CompactStripBuilders.kt`, `RealisticShadowTool.kt`)**:
  - Added reusable `showManualSliderInputDialog(...)` so tapping any slider value readout across Text, Image, Shape, Background, Effects, Filters, and Shadow panels opens a validated numeric input synced live with the slider thumb, `-`/`+` buttons, and preview callbacks.
  - Added `programmaticSync` guard to `CompactStripBuilders.kt` to prevent duplicate `onProgressChanged` events when using `-`/`+`, Reset, or manual numeric input.
  - Added forced readout resync (`tvVal.text = formatValue(valueState)`) inside `onStopTrackingTouch` across `ToolPanelShell.kt`, `CompactStripBuilders.kt`, and `RealisticShadowTool.kt` so slider thumbs and readouts can never drift out of sync.
- **Split Grid Engine Refactor (`SplitGridEngine.kt`)**:
  - Preserves the original target shape 100% intact (e.g., Circle stays Circle, Rect stays Rect, Custom Path stays Custom Path — no longer replaced with tiny square cell boxes).
  - Generates clean straight horizontal and vertical `BoundedShapeLabel.LINE` cutter layers spanning the target shape's tight bounds (rotated around the shape center to match `source.rotation`, with paired gutter boundary lines when `gutterX`/`gutterY` > 0).
  - Automatically groups the intact original shape and all generated straight grid lines into a single collapsed `LayerGroup(kind = LayerContainerKind.GROUP)` ready for immediate **Shape Builder** slicing and merging.
- **Shape Builder Selective Single-Line Cut & Cleanup (`VectorBooleanEngine.kt`)**:
  - Tightened `findStrokeSegmentAt` / `findStrokeSegmentsAlongSegment` `hitTol` to `(7.0 * invScale).coerceIn(2.5, 14.0)` so cutting/selecting one grid or stroke line targets only that segment without deleting neighboring parallel lines.
  - Added polyline length filtering (`segLen >= 2.0`) on commit to discard degenerate/zero-length stray line specks and orphan artifacts automatically.
- **Retains all v18 fixes** (Edit Points Live Corner separation & padding + jump-free relative drag, Single line drag touch padding, Rotate handle outward distance & larger hit target, Blend Tool auto-group).

## v20 — Exact Symmetrical Color Section Spacing & Consistent Inner Tool Card Layout
- **Exact Symmetrical Vertical Spacing Across Every Color System (`ColorGradientSectionBuilders.kt`, `FillSheetTool.kt`)**:
  - Matched the vertical gap between **`Color | Gradient` tab bar → Color Palette box** (`10dp`) and **Color Palette box → Shades / Tints / Tones card** (`10dp`) pixel-for-pixel across all 3 color builders in the app (including fixing `FillSheetTool.kt` where `outerStripRow` previously had `0dp` bottom margin!).
  - Harmonized `topHeaderRow` bottom margin (`6dp`), `segWrap` button height (`36dp` uniformly across all 3 color builders), `toneCard` padding (`8dp` symmetrically on all 4 sides), and `toneTabRow` bottom margin (`8dp`).
- **Retains all v18 & v19 updates** (Edit Points Live Corner separation & padding + jump-free relative drag, Single line drag touch padding, Rotate handle outward distance & larger hit target, Blend Tool auto-group, Global slider <-> manual numeric input bidirectional sync, Split Grid preserving original shapes with straight grid cutter lines, Shape Builder tighter single-line cut tolerance & degenerate speck cleanup).

## v21 — App-Wide Inner Tool Layout Symmetry Pass (13 Tool Files)
- **Uniform Card & Control Heights Across All Inner Tool Panels (Text, Image, Shape, Background, Effects)**:
  - Standardized all option/action boxy cards (`heightDp = 64/66/70/72`) to a uniform **`68dp`** and all compact sub-mode cards (`heightDp = 56/58/62`) to a uniform **`60dp`** across `13` tool files inside `ui/tools/`.
  - Standardized `RealisticShadowTool.kt` `-`/`+` slider buttons from `34dp` to **`32dp`** to match `ToolPanelShell.kt` and `PositionSizeOpacityTools.kt`.
  - Standardized `VectorBooleanTools.kt` Blend mode cards to **`60dp`**.
- **Symmetrical Vertical Padding & Spacing**:
  - Updated `buildPopupShell` inner content padding to symmetrical **`12dp / 8dp / 12dp / 8dp`**.
  - Updated `addTzPhotoEditSlider` vertical block padding to symmetrical **`6dp / 6dp`** and `addEnabledSection` header gap to **`6dp`**.
  - Harmonized asymmetrical inner row vertical paddings (`2/4` → `4/4`, `2/6` → `6/6`, `3/4` → `4/4`, `3/5` → `6/6`) across all inner tool panels (leaving templates untouched).
- **Retains all v18, v19, and v20 updates** (including exact `10dp` symmetrical Color tab → Palette → Shades/Tints/Tones spacing across all 3 color builders).

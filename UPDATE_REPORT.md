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

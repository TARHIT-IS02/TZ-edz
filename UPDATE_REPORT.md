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

package com.tzerone.tzphotoedit.engine

import android.graphics.Color
import com.tzerone.tzphotoedit.model.ArrowLayer
import com.tzerone.tzphotoedit.model.BezierLayer
import com.tzerone.tzphotoedit.model.CanvasLayer
import com.tzerone.tzphotoedit.model.FillType
import com.tzerone.tzphotoedit.model.LayerContainerKind
import com.tzerone.tzphotoedit.model.LayerGroup
import com.tzerone.tzphotoedit.model.MediaImportHelper
import com.tzerone.tzphotoedit.model.ProjectState
import com.tzerone.tzphotoedit.model.ShapeLayer
import com.tzerone.tzphotoedit.model.TextLayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Pure Kotlin Adobe Illustrator-style Blend Tool (W) engine.
 * Supports all 3 Illustrator Spacing modes (Smooth Color, Specified Steps, Specified Distance),
 * Orientation (Align to Page / Align to Path), and Reverse Spine stacking order.
 */
object BlendToolEngine {

    enum class BlendSpacingMode(val label: String) {
        SMOOTH_COLOR("Smooth Color"),
        SPECIFIED_STEPS("Steps"),
        SPECIFIED_DISTANCE("Distance")
    }

    enum class BlendOrientation(val label: String) {
        ALIGN_TO_PAGE("Align to Page"),
        ALIGN_TO_PATH("Align to Path")
    }

    fun isBlendSupported(layer: CanvasLayer?): Boolean {
        return layer is ShapeLayer ||
            layer is BezierLayer ||
            layer is ArrowLayer ||
            layer is TextLayer
    }

    fun computeStepCount(
        a: CanvasLayer,
        b: CanvasLayer,
        mode: BlendSpacingMode,
        steps: Int = 16,
        distancePx: Float = 24f
    ): Int {
        return when (mode) {
            BlendSpacingMode.SPECIFIED_STEPS -> steps.coerceIn(1, 200)
            BlendSpacingMode.SMOOTH_COLOR -> computeSmoothColorSteps(a, b)
            BlendSpacingMode.SPECIFIED_DISTANCE -> {
                val dist = hypot(b.x - a.x, b.y - a.y)
                val safeStep = distancePx.coerceIn(2f, 500f)
                (floor(dist / safeStep).toInt() - 1).coerceIn(1, 200)
            }
        }
    }

    fun generateBlend(
        project: ProjectState,
        selectedIds: Set<String>,
        steps: Int = 16,
        mode: BlendSpacingMode = BlendSpacingMode.SPECIFIED_STEPS,
        distancePx: Float = 24f,
        orientation: BlendOrientation = BlendOrientation.ALIGN_TO_PAGE,
        reverseSpine: Boolean = false
    ): Pair<ProjectState, Set<String>>? {
        val rawSources = project.layers.filter { it.id in selectedIds && isBlendSupported(it) }
        if (rawSources.size < 2) return null
        val sources = if (reverseSpine) rawSources.reversed() else rawSources

        val generated = ArrayList<CanvasLayer>()
        val generatedIds = LinkedHashSet<String>()
        val stamp = System.currentTimeMillis()
        val seq = MediaImportHelper.nextSequenceId()

        var outCounter = 0
        for (pairIdx in 0 until sources.lastIndex) {
            val a = sources[pairIdx]
            val b = sources[pairIdx + 1]
            val stepCount = computeStepCount(a, b, mode, steps, distancePx)
            val spineAngleDeg = (atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble()) * 180.0 / PI).toFloat()
            for (s in 1..stepCount) {
                val t = s.toFloat() / (stepCount + 1).toFloat()
                val blended = interpolateLayer(
                    a = a,
                    b = b,
                    t = t,
                    newId = "blend_${stamp}_${seq}_${outCounter}",
                    newName = "Blend Step ${outCounter + 1}",
                    orientation = orientation,
                    spineAngleDeg = spineAngleDeg
                )
                generated.add(blended)
                generatedIds.add(blended.id)
                outCounter++
            }
        }

        if (generated.isEmpty()) return null

        val orderedGenerated = if (reverseSpine) generated.reversed() else generated
        // Auto-group the source layers and all generated blend steps into a single Group layer
        val blendGroupId = "grp_blend_${stamp}_${seq}"
        val parentGroupId = rawSources.first().groupId
        val blendGroup = LayerGroup(
            id = blendGroupId,
            name = "Blend Group",
            parentGroupId = parentGroupId,
            expanded = false,
            kind = LayerContainerKind.GROUP
        )
        val sourceIds = rawSources.mapTo(HashSet()) { it.id }
        val groupedGenerated = orderedGenerated.map { it.copyBase(groupId = blendGroupId) }

        // Insert blended steps neatly between the source layers in stack order
        val insertIdx = project.layers.indexOfLast { it.id in selectedIds }.coerceAtLeast(0)
        val newLayers = ArrayList<CanvasLayer>(project.layers.size + groupedGenerated.size)
        for (i in project.layers.indices) {
            val layer = project.layers[i]
            if (i == insertIdx) {
                newLayers.addAll(groupedGenerated)
            }
            newLayers.add(if (layer.id in sourceIds) layer.copyBase(groupId = blendGroupId) else layer)
        }
        val updatedGroups = project.layerGroups + blendGroup
        return project.copy(layers = newLayers, layerGroups = updatedGroups) to generatedIds
    }

    private fun computeSmoothColorSteps(a: CanvasLayer, b: CanvasLayer): Int {
        val cA = extractPrimaryColor(a)
        val cB = extractPrimaryColor(b)
        val dr = abs(Color.red(cA) - Color.red(cB)).toFloat()
        val dg = abs(Color.green(cA) - Color.green(cB)).toFloat()
        val db = abs(Color.blue(cA) - Color.blue(cB)).toFloat()
        val dist = hypot(dr, hypot(dg, db))
        return (dist / 6.5f).roundToInt().coerceIn(8, 96)
    }

    private fun extractPrimaryColor(layer: CanvasLayer): Int {
        return when (layer) {
            is ShapeLayer -> layer.effectiveFillColor()
            is BezierLayer -> if (layer.fillEnabled) layer.color else layer.stroke.color
            is ArrowLayer -> layer.color
            is TextLayer -> layer.effectiveFillColor()
            else -> Color.WHITE
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun lerpColor(c1: Int, c2: Int, t: Float): Int {
        val a = lerp(Color.alpha(c1).toFloat(), Color.alpha(c2).toFloat(), t).roundToInt().coerceIn(0, 255)
        val r = lerp(Color.red(c1).toFloat(), Color.red(c2).toFloat(), t).roundToInt().coerceIn(0, 255)
        val g = lerp(Color.green(c1).toFloat(), Color.green(c2).toFloat(), t).roundToInt().coerceIn(0, 255)
        val b = lerp(Color.blue(c1).toFloat(), Color.blue(c2).toFloat(), t).roundToInt().coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }

    private fun lerpAngleDeg(a: Float, b: Float, t: Float): Float {
        var delta = ((b - a + 540f) % 360f) - 180f
        if (delta < -180f) delta += 360f
        return a + delta * t
    }

    private fun interpolateLayer(
        a: CanvasLayer,
        b: CanvasLayer,
        t: Float,
        newId: String,
        newName: String,
        orientation: BlendOrientation,
        spineAngleDeg: Float
    ): CanvasLayer {
        val nx = lerp(a.x, b.x, t)
        val ny = lerp(a.y, b.y, t)
        val nw = lerp(a.width, b.width, t).coerceAtLeast(1f)
        val nh = lerp(a.height, b.height, t).coerceAtLeast(1f)
        val nRot = when (orientation) {
            BlendOrientation.ALIGN_TO_PAGE -> lerpAngleDeg(a.rotation, b.rotation, t)
            BlendOrientation.ALIGN_TO_PATH -> lerpAngleDeg(a.rotation, b.rotation, t) + spineAngleDeg
        }
        val nOp = lerp(a.opacity.toFloat(), b.opacity.toFloat(), t).roundToInt().coerceIn(0, 100)

        return when {
            a is ShapeLayer && b is ShapeLayer -> {
                val nColor = lerpColor(a.effectiveFillColor(), b.effectiveFillColor(), t)
                val nFillOp = lerp(a.fillOpacity.toFloat(), b.fillOpacity.toFloat(), t).roundToInt().coerceIn(0, 100)
                val nCr = lerp(a.cornerRadius.toFloat(), b.cornerRadius.toFloat(), t).roundToInt().coerceIn(0, 100)
                val nStrokeW = lerp(a.stroke.width, b.stroke.width, t).coerceAtLeast(0f)
                val nStrokeC = lerpColor(a.stroke.color, b.stroke.color, t)
                val nStrokeOn = a.stroke.enabled || b.stroke.enabled
                val nFillOn = a.effectiveFillType() != FillType.NONE || b.effectiveFillType() != FillType.NONE
                a.copy(
                    id = newId,
                    name = newName,
                    x = nx,
                    y = ny,
                    width = nw,
                    height = nh,
                    rotation = nRot,
                    opacity = nOp,
                    cornerRadius = nCr,
                    cornerRadii = if (nCr > 0) listOf(nCr.toFloat(), nCr.toFloat(), nCr.toFloat(), nCr.toFloat()) else null,
                    fillType = if (nFillOn) FillType.COLOR else FillType.NONE,
                    colorEnabled = nFillOn,
                    color = nColor,
                    gradient = a.gradient,
                    fillOpacity = nFillOp,
                    stroke = a.stroke.copy(
                        enabled = nStrokeOn && nStrokeW > 0f,
                        color = nStrokeC,
                        width = nStrokeW
                    ),
                    groupId = null
                )
            }
            a is BezierLayer && b is BezierLayer -> {
                val nColor = lerpColor(a.color, b.color, t)
                val nStrokeC = lerpColor(a.stroke.color, b.stroke.color, t)
                val nStrokeW = lerp(a.stroke.width, b.stroke.width, t).coerceAtLeast(0.5f)
                val sameCount = a.anchors.size == b.anchors.size && a.anchors.isNotEmpty()
                val nAnchors = if (sameCount) {
                    a.anchors.indices.map { idx ->
                        val p1 = a.anchors[idx]
                        val p2 = b.anchors[idx]
                        p1.copy(
                            x = lerp(p1.x, p2.x, t),
                            y = lerp(p1.y, p2.y, t),
                            ctrlInX = lerp(p1.ctrlInX, p2.ctrlInX, t),
                            ctrlInY = lerp(p1.ctrlInY, p2.ctrlInY, t),
                            ctrlOutX = lerp(p1.ctrlOutX, p2.ctrlOutX, t),
                            ctrlOutY = lerp(p1.ctrlOutY, p2.ctrlOutY, t)
                        )
                    }
                } else {
                    a.anchors
                }
                a.copy(
                    id = newId,
                    name = newName,
                    x = nx,
                    y = ny,
                    width = nw,
                    height = nh,
                    rotation = nRot,
                    opacity = nOp,
                    anchors = nAnchors,
                    color = nColor,
                    stroke = a.stroke.copy(
                        enabled = a.stroke.enabled || b.stroke.enabled,
                        color = nStrokeC,
                        width = nStrokeW
                    ),
                    groupId = null
                )
            }
            a is ArrowLayer && b is ArrowLayer -> {
                val nColor = lerpColor(a.color, b.color, t)
                a.copy(
                    id = newId,
                    name = newName,
                    x = nx,
                    y = ny,
                    width = nw,
                    height = nh,
                    rotation = nRot,
                    opacity = nOp,
                    stemWidth = lerp(a.stemWidth, b.stemWidth, t).coerceAtLeast(1f),
                    headSize = lerp(a.headSize, b.headSize, t).coerceAtLeast(2f),
                    color = nColor,
                    stroke = a.stroke.copy(
                        enabled = a.stroke.enabled || b.stroke.enabled,
                        color = lerpColor(a.stroke.color, b.stroke.color, t),
                        width = lerp(a.stroke.width, b.stroke.width, t).coerceAtLeast(0f)
                    ),
                    groupId = null
                )
            }
            a is TextLayer && b is TextLayer -> {
                a.copy(
                    id = newId,
                    name = newName,
                    x = nx,
                    y = ny,
                    rotation = nRot,
                    opacity = nOp,
                    fontSize = lerp(a.fontSize, b.fontSize, t).coerceAtLeast(6f),
                    color = lerpColor(a.effectiveFillColor(), b.effectiveFillColor(), t),
                    stroke = a.stroke.copy(
                        enabled = a.stroke.enabled || b.stroke.enabled,
                        color = lerpColor(a.stroke.color, b.stroke.color, t),
                        width = lerp(a.stroke.width, b.stroke.width, t).coerceAtLeast(0f)
                    ),
                    groupId = null
                )
            }
            else -> {
                val nColor = lerpColor(extractPrimaryColor(a), extractPrimaryColor(b), t)
                when (a) {
                    is ShapeLayer -> a.copy(id = newId, name = newName, x = nx, y = ny, width = nw, height = nh, rotation = nRot, opacity = nOp, color = nColor, gradient = a.gradient, groupId = null)
                    is BezierLayer -> a.copy(id = newId, name = newName, x = nx, y = ny, width = nw, height = nh, rotation = nRot, opacity = nOp, color = nColor, groupId = null)
                    is ArrowLayer -> a.copy(id = newId, name = newName, x = nx, y = ny, width = nw, height = nh, rotation = nRot, opacity = nOp, color = nColor, groupId = null)
                    is TextLayer -> a.copy(id = newId, name = newName, x = nx, y = ny, rotation = nRot, opacity = nOp, color = nColor, groupId = null)
                    else -> a
                }
            }
        }
    }
}

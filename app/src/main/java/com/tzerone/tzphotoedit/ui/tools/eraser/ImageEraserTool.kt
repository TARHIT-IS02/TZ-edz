package com.tzerone.tzphotoedit.ui.tools

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.tzerone.tzphotoedit.R
import com.tzerone.tzphotoedit.engine.BrushEngine
import com.tzerone.tzphotoedit.model.CanvasLayer
import com.tzerone.tzphotoedit.model.ImageLayer
import com.tzerone.tzphotoedit.ui.AdvanceDialogs
import com.tzerone.tzphotoedit.ui.ThemeManager
import com.tzerone.tzphotoedit.view.CanvasStageView
import kotlin.math.roundToInt

/**
 * Modern Image Eraser tool upgraded to match the Vector/Shape Eraser brush system layout:
 * - Red active Eraser header bar with Undo Erase & Reset icon actions
 * - Full-width Brush Picker selector with live stroke preview & custom brush support
 * - Symmetrical Size, Hardness, Opacity, and Flow sliders with live center preview
 */
internal fun ToolPanelHost.buildImageEraserToolUi(body: LinearLayout, sel: CanvasLayer?): Boolean {
    if (sel !is ImageLayer) return true
    val eraserCfg = canvasStage.imageEraserConfig
    eraserCfg.eraser = true
    canvasStage.toolMode = CanvasStageView.StageToolMode.BITMAP_ERASER

    buildPopupShell(
        body = body,
        centerVertically = true,
        onReset = {
            (getSelectedLayer() as? ImageLayer)?.let {
                updateSelectedLayerLive(it.copy(eraserStrokes = emptyList()))
            }
            canvasStage.hideBrushCenterPreview()
        }
    ) { left ->
        val d = isDark()
        val cardBgCol = ThemeManager.cardBg(d)
        val borderCol = ThemeManager.borderColor(d)
        val panelSecBg = ThemeManager.panelSecondaryBg(d)
        val txtPri = ThemeManager.textPrimary(d)
        val txtSec = ThemeManager.textSecondary(d)
        val accentEraser = Color.parseColor("#EF4444")
        val curPreset = BrushEngine.presetOf(eraserCfg.presetId)

        // Header bar matching MirrorAndPaintTools.kt (36dp pill height, 10dp container radius)
        val headerBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(panelSecBg)
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), borderCol)
            }
            setPadding(dp(3), dp(3), dp(3), dp(3))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        }

        val modeBadge = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(accentEraser)
                cornerRadius = dp(8).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                marginEnd = dp(4)
            }
            setPadding(dp(8), dp(6), dp(8), dp(6))
            addView(ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply { marginEnd = dp(6) }
                setImageResource(R.drawable.ic_eraser)
                setColorFilter(Color.WHITE)
            })
            addView(TextView(context).apply {
                text = "Eraser Brush"
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                isSingleLine = true
            })
        }
        headerBar.addView(modeBadge)

        fun makeActionChip(iconRes: Int, label: String, tint: Int, marginEndDp: Int, onClick: () -> Unit): LinearLayout {
            return LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                contentDescription = label
                background = GradientDrawable().apply {
                    setColor(cardBgCol)
                    cornerRadius = dp(8).toFloat()
                    setStroke(dp(1), borderCol)
                }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(36)).apply {
                    if (marginEndDp > 0) marginEnd = dp(marginEndDp)
                }
                setPadding(dp(10), dp(6), dp(10), dp(6))
                addView(ImageView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(4) }
                    setImageResource(iconRes)
                    setColorFilter(tint)
                })
                addView(TextView(context).apply {
                    text = label
                    textSize = 11f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(tint)
                    isSingleLine = true
                })
                setOnClickListener { onClick() }
            }
        }

        headerBar.addView(
            makeActionChip(R.drawable.ic_hdr_undo, "Undo", txtPri, marginEndDp = 4) {
                (getSelectedLayer() as? ImageLayer)?.let {
                    updateSelectedLayerLive(it.copy(eraserStrokes = it.eraserStrokes.dropLast(1)))
                }
            }
        )
        headerBar.addView(
            makeActionChip(R.drawable.ic_reset, "Reset", accentEraser, marginEndDp = 0) {
                (getSelectedLayer() as? ImageLayer)?.let {
                    updateSelectedLayerLive(it.copy(eraserStrokes = emptyList()))
                }
                canvasStage.hideBrushCenterPreview()
            }
        )
        left.addView(headerBar)

        // Full-width Brush Picker selector matching MirrorAndPaintTools.kt & DrawTool.kt
        val brushRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }

        val presetBtn = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            contentDescription = "Select Eraser Brush"
            background = GradientDrawable().apply {
                setColor(cardBgCol)
                cornerRadius = dp(8).toFloat()
                setStroke(dp(1), borderCol)
            }
            setPadding(dp(10), dp(4), dp(10), dp(4))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(36))
        }
        val ivPresetPreview = ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(22)).apply { marginEnd = dp(8) }
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageBitmap(BrushEngine.drawBrushStrokePreview(dp(48), dp(22), curPreset, accentEraser, eraserCfg.hardness))
        }
        val tvPresetName = TextView(context).apply {
            text = curPreset.name
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(txtPri)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvChevron = TextView(context).apply {
            text = "▾"
            textSize = 13f
            setTextColor(txtSec)
            setPadding(dp(6), 0, 0, 0)
        }
        presetBtn.addView(ivPresetPreview)
        presetBtn.addView(tvPresetName)
        presetBtn.addView(tvChevron)
        brushRow.addView(presetBtn)
        left.addView(brushRow)

        lateinit var hardnessCtrl: SliderControl

        fun updateEraserVisuals() {
            val activePreset = BrushEngine.presetOf(eraserCfg.presetId)
            ivPresetPreview.setImageBitmap(
                BrushEngine.drawBrushStrokePreview(dp(48), dp(22), activePreset, accentEraser, eraserCfg.hardness)
            )
            tvPresetName.text = activePreset.name
        }

        fun showLiveEraserPreview(label: String = "${eraserCfg.width.roundToInt()} px") {
            cancelHideBrushPreview()
            canvasStage.showBrushCenterPreview(eraserCfg.width, label)
            scheduleHideBrushPreview()
        }

        presetBtn.setOnClickListener {
            AdvanceDialogs.showBrushPickerDialog(context, eraserCfg.presetId, accentEraser) { picked ->
                eraserCfg.presetId = picked.id
                eraserCfg.hardness = picked.defaultHardness
                eraserCfg.eraser = true
                hardnessCtrl.setValue(picked.defaultHardness)
                canvasStage.toolMode = CanvasStageView.StageToolMode.BITMAP_ERASER
                updateEraserVisuals()
            }
        }

        addTzPhotoEditSlider(
            parent = left,
            label = "size",
            min = 1,
            max = 400,
            current = eraserCfg.width.roundToInt().coerceIn(1, 400),
            formatValue = { "${it}px" },
            onStopTracking = { scheduleHideBrushPreview() }
        ) { v ->
            eraserCfg.width = v.toFloat()
            showLiveEraserPreview()
        }
        hardnessCtrl = addTzPhotoEditSlider(
            parent = left,
            label = "hardness",
            min = 0,
            max = 100,
            current = eraserCfg.hardness,
            formatValue = { "$it%" },
            onStopTracking = { scheduleHideBrushPreview() }
        ) { v ->
            eraserCfg.hardness = v
            updateEraserVisuals()
            showLiveEraserPreview("Hardness $v%")
        }
        addTzPhotoEditSlider(
            parent = left,
            label = "opacity",
            min = 1,
            max = 100,
            current = eraserCfg.opacity,
            formatValue = { "$it%" },
            onStopTracking = { scheduleHideBrushPreview() }
        ) { v ->
            eraserCfg.opacity = v
            showLiveEraserPreview("Opacity $v%")
        }
        addTzPhotoEditSlider(
            parent = left,
            label = "flow",
            min = 1,
            max = 100,
            current = eraserCfg.flow,
            formatValue = { "$it%" },
            onStopTracking = { scheduleHideBrushPreview() }
        ) { v ->
            eraserCfg.flow = v
            showLiveEraserPreview("Flow $v%")
        }
    }
    return true
}

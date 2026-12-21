package masahif.alquran.alkarim.render

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.util.SparseArray

/** One QCF V2 code represents an entire word. Never reuse it across page fonts. */
class WordOutlines {
    private class Glyph(val outline: Path, val advance: Float)
    private val glyphs = SparseArray<Glyph>()
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG or Paint.LINEAR_TEXT_FLAG)
    private val scale = Matrix()

    init {
        pen.hinting = Paint.HINTING_OFF
        pen.textSize = 1000f
        scale.setScale(0.1f, 0.1f)
    }

    fun select(face: Typeface) {
        if (pen.typeface !== face) {
            glyphs.clear()
            pen.typeface = face
        }
    }

    fun width(text: String, offset: Int): Float {
        val code = text[offset].code
        val cached = glyphs.get(code)
        if (cached != null) return cached.advance
        val outline = Path()
        pen.getTextPath(text, offset, offset + 1, 0f, 0f, outline)
        outline.transform(scale)
        val advance = pen.measureText(text, offset, offset + 1) * 0.1f
        glyphs.put(code, Glyph(outline, advance))
        return advance
    }

    // The measurement pass prepares all outlines before the drawing pass.
    fun draw(canvas: Canvas, paint: Paint, text: String, offset: Int, x: Float) {
        val glyph = glyphs.get(text[offset].code)
        canvas.save()
        canvas.translate(x, 0f)
        canvas.drawPath(glyph.outline, paint)
        canvas.restore()
    }
}
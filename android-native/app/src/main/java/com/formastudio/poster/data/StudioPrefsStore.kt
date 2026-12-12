package com.formastudio.poster.data

import android.content.Context
import com.formastudio.poster.model.CustomPoint
import com.formastudio.poster.model.SavedCustomShape
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persistent lightweight store for:
 * - Saved Custom Colors (max 48, F-58)
 * - My Custom Shapes (max 40, F-43)
 * - Grid & Ruler preferences (F-13)
 */
object StudioPrefsStore {
    private const val PREFS = "forma_studio_user_prefs_v2"
    private const val KEY_COLORS = "saved_colors"
    private const val KEY_SHAPES = "my_custom_shapes"
    private const val KEY_GRID_SIZE = "grid_size"
    private const val KEY_SHOW_RULERS = "show_rulers"
    private const val KEY_SNAP_GRID = "snap_grid"

    private const val MAX_COLORS = 48
    private const val MAX_SHAPES = 40

    fun loadSavedColors(context: Context): List<Long> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_COLORS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    add(arr.optLong(i))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addSavedColor(context: Context, argb: Long): List<Long> {
        val list = loadSavedColors(context).toMutableList()
        list.remove(argb)
        list.add(0, argb)
        val trimmed = list.take(MAX_COLORS)
        saveColorsList(context, trimmed)
        return trimmed
    }

    fun removeSavedColor(context: Context, argb: Long): List<Long> {
        val list = loadSavedColors(context).filterNot { it == argb }
        saveColorsList(context, list)
        return list
    }

    private fun saveColorsList(context: Context, colors: List<Long>) {
        val arr = JSONArray()
        colors.forEach { arr.put(it) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_COLORS, arr.toString())
            .apply()
    }

    fun loadCustomShapes(context: Context): List<SavedCustomShape> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_SHAPES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val ptsArr = o.optJSONArray("points") ?: JSONArray()
                    val pts = buildList {
                        for (j in 0 until ptsArr.length()) {
                            val po = ptsArr.optJSONObject(j) ?: continue
                            add(CustomPoint(po.optDouble("x", 0.5).toFloat(), po.optDouble("y", 0.5).toFloat()))
                        }
                    }
                    if (pts.size >= 2) {
                        add(
                            SavedCustomShape(
                                id = o.optString("id"),
                                name = o.optString("name", "My Shape"),
                                points = pts,
                                smooth = o.optBoolean("smooth", false),
                                closed = o.optBoolean("closed", true)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomShape(context: Context, shape: SavedCustomShape): List<SavedCustomShape> {
        val list = loadCustomShapes(context).filterNot { it.id == shape.id }.toMutableList()
        list.add(0, shape)
        val trimmed = list.take(MAX_SHAPES)
        persistShapes(context, trimmed)
        return trimmed
    }

    fun deleteCustomShape(context: Context, id: String): List<SavedCustomShape> {
        val list = loadCustomShapes(context).filterNot { it.id == id }
        persistShapes(context, list)
        return list
    }

    private fun persistShapes(context: Context, shapes: List<SavedCustomShape>) {
        val arr = JSONArray()
        shapes.forEach { s ->
            val pts = JSONArray()
            s.points.forEach { p ->
                pts.put(JSONObject().apply {
                    put("x", p.x.toDouble())
                    put("y", p.y.toDouble())
                })
            }
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("smooth", s.smooth)
                put("closed", s.closed)
                put("points", pts)
            })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SHAPES, arr.toString())
            .apply()
    }

    fun loadGridSize(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_GRID_SIZE, 60).coerceIn(10, 200)

    fun saveGridSize(context: Context, size: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_GRID_SIZE, size.coerceIn(10, 200)).apply()
    }

    fun loadShowRulers(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SHOW_RULERS, false)

    fun saveShowRulers(context: Context, show: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHOW_RULERS, show).apply()
    }

    fun loadSnapToGrid(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SNAP_GRID, false)

    fun saveSnapToGrid(context: Context, snap: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SNAP_GRID, snap).apply()
    }
}

package com.lwmoment.app.manage

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.lwmoment.app.photo.DEFAULT_FILTERS
import com.lwmoment.app.photo.PhotoFilter
import com.lwmoment.app.photo.PhotoFrame

object FilterFrameManager {

    private const val KEY_CUSTOM_FILTERS = "custom_filters"
    private const val KEY_CUSTOM_FRAMES = "custom_frames"
    private const val KEY_DISABLED_FILTERS = "disabled_filters"
    private val gson = Gson()

    fun getFilters(context: Context): List<PhotoFilter> {
        val prefs = context.getSharedPreferences("lwmoment", Context.MODE_PRIVATE)
        val disabled = prefs.getStringSet(KEY_DISABLED_FILTERS, emptySet()) ?: emptySet()

        // Built-in filters (exclude disabled)
        val builtIn = DEFAULT_FILTERS.filter { it.id !in disabled }

        // Custom filters from JSON
        val json = prefs.getString(KEY_CUSTOM_FILTERS, "[]")
        val type = object : TypeToken<List<PhotoFilter>>() {}.type
        val custom = try { gson.fromJson<List<PhotoFilter>>(json, type) } catch (e: Exception) { emptyList() }

        return builtIn + custom
    }

    fun getFrames(context: Context): List<PhotoFrame> {
        val prefs = context.getSharedPreferences("lwmoment", Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_CUSTOM_FRAMES, "[]")
        val type = object : TypeToken<List<PhotoFrame>>() {}.type
        val custom = try { gson.fromJson<List<PhotoFrame>>(json, type) } catch (e: Exception) { emptyList() }

        // Built-in "No Frame" option
        val noFrame = PhotoFrame("no_frame", "Tanpa Frame", isBuiltIn = true)
        return listOf(noFrame) + custom
    }

    fun addCustomFrame(context: Context, frame: PhotoFrame) {
        val prefs = context.getSharedPreferences("lwmoment", Context.MODE_PRIVATE)
        val frames = getCustomFrames(context).toMutableList()
        frames.add(frame)
        prefs.edit().putString(KEY_CUSTOM_FRAMES, gson.toJson(frames)).apply()
    }

    fun deleteFrame(context: Context, frameId: String) {
        val prefs = context.getSharedPreferences("lwmoment", Context.MODE_PRIVATE)
        val frames = getCustomFrames(context).filter { it.id != frameId }
        prefs.edit().putString(KEY_CUSTOM_FRAMES, gson.toJson(frames)).apply()
    }

    fun disableBuiltInFilter(context: Context, filterId: String) {
        val prefs = context.getSharedPreferences("lwmoment", Context.MODE_PRIVATE)
        val disabled = (prefs.getStringSet(KEY_DISABLED_FILTERS, mutableSetOf()) ?: mutableSetOf())
            .toMutableSet()
        disabled.add(filterId)
        prefs.edit().putStringSet(KEY_DISABLED_FILTERS, disabled).apply()
    }

    fun enableBuiltInFilter(context: Context, filterId: String) {
        val prefs = context.getSharedPreferences("lwmoment", Context.MODE_PRIVATE)
        val disabled = (prefs.getStringSet(KEY_DISABLED_FILTERS, mutableSetOf()) ?: mutableSetOf())
            .toMutableSet()
        disabled.remove(filterId)
        prefs.edit().putStringSet(KEY_DISABLED_FILTERS, disabled).apply()
    }

    fun isFilterEnabled(context: Context, filterId: String): Boolean {
        val prefs = context.getSharedPreferences("lwmoment", Context.MODE_PRIVATE)
        val disabled = prefs.getStringSet(KEY_DISABLED_FILTERS, emptySet()) ?: emptySet()
        return filterId !in disabled
    }

    private fun getCustomFrames(context: Context): List<PhotoFrame> {
        val prefs = context.getSharedPreferences("lwmoment", Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_CUSTOM_FRAMES, "[]")
        val type = object : TypeToken<List<PhotoFrame>>() {}.type
        return try { gson.fromJson(json, type) } catch (e: Exception) { emptyList() }
    }
}

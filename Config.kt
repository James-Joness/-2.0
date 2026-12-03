package app.olenemer.data

import android.content.Context

data class MetricItem(val id: String, val enabled: Boolean)

data class OverlayConfig(
    val items: List<MetricItem>,
    val nickOnLoading: Boolean = false,
    val nickInBattle: Boolean = true,
    val clanTag: Boolean = false,
    val labels: Boolean = false,
    val colors: Boolean = true,
    val alliesX: Float = 0f,
    val alliesY: Float = 0.05f,
    val enemiesX: Float = 1f,
    val enemiesY: Float = 0.05f
) {
    val enabledMetrics: List<Metric>
        get() = items.filter { it.enabled }.mapNotNull { Metrics.byId(it.id) }

    companion object {
        fun defaultItems() = Metrics.all.mapIndexed { i, m -> MetricItem(m.id, i < 4) }
    }
}

class SettingsRepository(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("overlay_config", Context.MODE_PRIVATE)

    fun load(): OverlayConfig {
        val parsed = sp.getString("items", null)?.split(",")?.mapNotNull {
            val p = it.split(":")
            if (p.size == 2 && Metrics.byId(p[0]) != null) MetricItem(p[0], p[1] == "1") else null
        } ?: emptyList()
        val missing = Metrics.all.filter { m -> parsed.none { it.id == m.id } }
            .map { MetricItem(it.id, false) }
        val items = if (parsed.isEmpty()) OverlayConfig.defaultItems() else parsed + missing
        return OverlayConfig(
            items = items,
            nickOnLoading = sp.getBoolean("nickOnLoading", false),
            nickInBattle = sp.getBoolean("nickInBattle", true),
            clanTag = sp.getBoolean("clanTag", false),
            labels = sp.getBoolean("labels", false),
            colors = sp.getBoolean("colors", true),
            alliesX = sp.getFloat("alliesX", 0f),
            alliesY = sp.getFloat("alliesY", 0.05f),
            enemiesX = sp.getFloat("enemiesX", 1f),
            enemiesY = sp.getFloat("enemiesY", 0.05f)
        )
    }

    fun save(c: OverlayConfig) {
        sp.edit()
            .putString("items", c.items.joinToString(",") { "${it.id}:${if (it.enabled) 1 else 0}" })
            .putBoolean("nickOnLoading", c.nickOnLoading)
            .putBoolean("nickInBattle", c.nickInBattle)
            .putBoolean("clanTag", c.clanTag)
            .putBoolean("labels", c.labels)
            .putBoolean("colors", c.colors)
            .putFloat("alliesX", c.alliesX)
            .putFloat("alliesY", c.alliesY)
            .putFloat("enemiesX", c.enemiesX)
            .putFloat("enemiesY", c.enemiesY)
            .apply()
    }
}

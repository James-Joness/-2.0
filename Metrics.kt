package app.olenemer.data

import java.util.Locale

object Palette {
    val RED = 0xFFFE0E00.toInt()
    val ORANGE = 0xFFFE7903.toInt()
    val YELLOW = 0xFFF8F400.toInt()
    val GREEN = 0xFF60FF00.toInt()
    val TEAL = 0xFF02C9B3.toInt()
    val BLUE = 0xFF4AA8FF.toInt()
    val PURPLE = 0xFFD042F3.toInt()
    val WHITE = 0xFFFFFFFF.toInt()
    val GRAY = 0xFF9AA0A6.toInt()
    val ramp = listOf(RED, ORANGE, YELLOW, GREEN, TEAL, BLUE, PURPLE)
}

/** 6 порогов → 7 цветов (красный … фиолетовый). Значения приблизительные, подгоним позже. */
class ColorScale(private val limits: List<Double>) {
    fun color(v: Double): Int {
        val i = limits.indexOfFirst { v < it }
        return Palette.ramp[if (i < 0) limits.size else i]
    }
}

data class Metric(
    val id: String,
    val title: String,
    val description: String,
    val label: String,
    val scale: ColorScale?,
    val value: (PlayerStats) -> Double,
    val format: (PlayerStats) -> String
)

private fun f(fmt: String, v: Double) = String.format(Locale.US, fmt, v)

object Metrics {
    // Порядок = порядок по умолчанию (первые 4 включены)
    val all = listOf(
        Metric("wn7", "WN7", "Рейтинг эффективности", "WN7",
            ColorScale(listOf(600.0, 800.0, 950.0, 1300.0, 1500.0, 1800.0)),
            { it.wn7.toDouble() }, { it.wn7.toString() }),
        Metric("frags", "Фраги за бой", "Уничтожено противников за бой", "F",
            null, { it.avgFrags }, { f("%.2f", it.avgFrags) }),
        Metric("winrate", "Процент побед", "Доля выигранных боёв", "WR",
            ColorScale(listOf(46.0, 48.0, 50.0, 54.0, 58.0, 63.0)),
            { it.winrate }, { f("%.1f%%", it.winrate) }),
        Metric("battles", "Бои", "Всего боёв на аккаунте", "B",
            ColorScale(listOf(1000.0, 2500.0, 5000.0, 10000.0, 14000.0, 35000.0)),
            { it.battles.toDouble() },
            {
                val b = it.battles
                when {
                    b < 1000 -> b.toString()
                    b < 10000 -> f("%.1fk", b / 1000.0)
                    else -> f("%.0fk", b / 1000.0)
                }
            }),
        Metric("damage", "Средний урон", "Урон за бой", "DMG",
            ColorScale(listOf(700.0, 1000.0, 1300.0, 1700.0, 2200.0, 2800.0)),
            { it.avgDamage.toDouble() }, { it.avgDamage.toString() }),
        Metric("level", "Средний уровень", "Средний уровень техники с учётом числа боёв", "LVL",
            null, { it.avgLevel }, { f("%.1f", it.avgLevel) }),
        Metric("survival", "Выживаемость", "Доля боёв, в которых танк выжил", "SR",
            ColorScale(listOf(30.0, 38.0, 45.0, 52.0, 60.0, 68.0)),
            { it.survival }, { f("%.0f%%", it.survival) }),
        Metric("accuracy", "Точность", "Доля попаданий от выстрелов", "ACC",
            ColorScale(listOf(60.0, 66.0, 72.0, 78.0, 84.0, 90.0)),
            { it.accuracy }, { f("%.0f%%", it.accuracy) }),
        Metric("xp", "Средний опыт", "Опыт за бой", "XP",
            ColorScale(listOf(400.0, 600.0, 800.0, 1000.0, 1300.0, 1700.0)),
            { it.avgXp.toDouble() }, { it.avgXp.toString() }),
        Metric("ratio", "Коэффициент урона", "Нанесённый урон к полученному", "K/D",
            ColorScale(listOf(0.6, 0.8, 1.0, 1.3, 1.6, 2.0)),
            { it.damageRatio }, { f("%.2f", it.damageRatio) })
    )

    fun byId(id: String): Metric? = all.firstOrNull { it.id == id }
}

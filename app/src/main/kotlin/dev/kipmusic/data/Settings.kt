package dev.kipmusic.data

import dev.kipmusic.core.Pick
import dev.kipmusic.core.Sex
import dev.kipmusic.core.Body
import dev.kipmusic.core.City
import dev.kipmusic.core.DistanceUnit
import dev.kipmusic.core.Dst
import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.KeyTheme
import dev.kipmusic.core.Look
import dev.kipmusic.core.Stage
import dev.kipmusic.core.Units
import dev.kipmusic.core.WaterReminder
import dev.kipmusic.core.Trail
import dev.kipmusic.core.follows
import java.util.Locale
import org.json.JSONObject

/** How long the turn between the phone and the run takes, as a part of the usual time. */
enum class TurnPace(val time: Float) { Slow(1.6f), Normal(1f), Fast(.5f) }

/** [Classic] has its menus at the bottom, [Phone] a home screen with icons. */
enum class AppStyle { Classic, Phone }

/** How strongly the classic style wears the weather. */
enum class Backdrop { Vivid, Calm }

/** Size of text and keys. [scale] multiplies the design's measure, the scene and the hand do not change. */
enum class ScreenSize(val scale: Float) { Small(.78f), Medium(.88f), Large(1f) }

/** The user's choices. Kept in metres, kg and ml. */
data class Settings(
    val mile: Boolean = false,
    val speed: Boolean = false,
    val fahrenheit: Boolean = false,
    val pound: Boolean = false,
    val ounce: Boolean = false,
    /** Empty means the phone's language. */
    val language: String = "",
    val h12: Boolean = false,
    val sundayFirst: Boolean = false,
    /** When `null`, time and weather come from the location. */
    val city: City? = null,
    val dst: Dst = Dst.Auto,
    /** When `null`, the phone's motion setting is followed. */
    val animation: Boolean? = null,
    val weightKg: Double = 70.0,
    val heightCm: Int = 172,
    val age: Int = 30,
    val sex: Sex = Sex.Unsaid,
    val dayMeters: Double = 6_000.0,
    val weekMeters: Double = 20_000.0,
    val weekRuns: Int = 4,
    val maxRest: Int = 2,
    val waterGoal: Int = 2_500,
    val reminder: WaterReminder = WaterReminder(),
    val look: Look = Look(),
    val theme: KeyTheme = KeyTheme(),
    val stage: Stage = Stage(),
    val goal: Goal = Goal(GoalType.Distance, 6_000.0),
    /** First day of the last week whose review was opened. */
    val seenWeek: String = "",
    /** Music volume while recording a podcast, 0-100. */
    val duck: Int = 20,
    val size: ScreenSize = ScreenSize.Medium,
    /** First day of the last week whose review was announced. */
    val toldWeek: String = "",
    val turnPace: TurnPace = TurnPace.Normal,
    /** The app is on a phone in the hand. Otherwise it fills the screen. */
    val firstPerson: Boolean = false,
    /** The panel of the run screen is pulled down. */
    val runFolded: Boolean = false,
    /** Runs are accompanied by the music of another app. */
    val otherApp: Boolean = false,
    /** The route drawn for the next run. */
    val trail: Trail = Trail(),
    /** The day whose report was opened last. */
    val seenDay: String = "",
    /** The day whose report was announced last. */
    val toldDay: String = "",
    /** The report of the day is announced in the evening. */
    val dayReport: Boolean = true,
    val style: AppStyle = AppStyle.Classic,
    val backdrop: Backdrop = Backdrop.Vivid,
    /** What the runner wants to be called. */
    val name: String = "",
    /** The setup was gone through. */
    val welcomed: Boolean = false,
    /** Each screen is explained when it opens for the first time. */
    val tips: Boolean = true,
    /** Names of the screens that were explained. */
    val toured: Set<String> = emptySet(),
    /** New versions of the app are looked for and announced. */
    val updates: Boolean = true,
    /** The last version that was announced. */
    val toldVersion: String = "",
    /** The version being installed from within the app. */
    val updating: String = "",
    /** Songs and podcasts also play over mobile data. */
    val mobileData: Boolean = false,
) {
    val classic: Boolean get() = style == AppStyle.Classic || !Features.phoneLook

    /** The phone is seen in the hand. */
    val held: Boolean get() = firstPerson && !classic

    val body: Body get() = Body(heightCm, weightKg, age, sex)

    /** The first values, the setup is gone through again. The name and what belongs to the next run stay, and so does what was already seen, or it would be announced again. */
    fun reset() = Settings(name = name, goal = goal, trail = trail, otherApp = otherApp, seenWeek = seenWeek, toldWeek = toldWeek, seenDay = seenDay, toldDay = toldDay, toldVersion = toldVersion, updating = updating)

    /** The route the next run follows. */
    val route: Trail? get() = trail.takeIf { goal.follows(it.line) }

    fun units(locale: Locale) = Units(if (mile) DistanceUnit.Mile else DistanceUnit.Km, speed, fahrenheit, pound, ounce, locale)

    fun encode(): String = JSONObject()
        .put("mile", mile).put("speed", speed).put("fahrenheit", fahrenheit).put("pound", pound).put("ounce", ounce)
        .put("language", language).put("h12", h12).put("sundayFirst", sundayFirst)
        .put("city", city?.name).put("dst", dst.name).put("animation", animation)
        .put("weightKg", weightKg).put("dayMeters", dayMeters).put("weekMeters", weekMeters).put("weekRuns", weekRuns)
        .put("maxRest", maxRest).put("waterGoal", waterGoal)
        .put("remind", reminder.on).put("remindEvery", reminder.everyHours).put("remindFrom", reminder.startHour)
        .put("remindTo", reminder.endHour).put("remindAfterRun", reminder.afterRun)
        .put("look", look.encode()).put("theme", theme.encode()).put("stage", stage.encode())
        .put("goalType", goal.type.name).put("goalValue", goal.value)
        .put("seenWeek", seenWeek).put("toldWeek", toldWeek).put("duck", duck).put("size", size.name).put("turnPace", turnPace.name).put("firstPerson", firstPerson).put("runFolded", runFolded).put("otherApp", otherApp).put("trail", trail.text())
        .put("heightCm", heightCm).put("age", age).put("sex", sex.name).put("seenDay", seenDay).put("toldDay", toldDay).put("dayReport", dayReport).put("style", style.name).put("backdrop", backdrop.name).put("name", name)
        .put("welcomed", welcomed).put("tips", tips).put("toured", toured.joinToString(","))
        .put("updates", updates).put("toldVersion", toldVersion).put("updating", updating).put("mobileData", mobileData)
        .toString()

    companion object {
        /** A missing or unknown value stays at its default. */
        fun decode(text: String?): Settings {
            val j = runCatching { JSONObject(text ?: "{}") }.getOrElse { JSONObject() }
            val d = Settings()
            fun flag(key: String, default: Boolean) = j.optBoolean(key, default)
            fun whole(key: String, default: Int, range: IntRange) = j.optInt(key, default).takeIf { it in range } ?: default
            fun meters(key: String, default: Double) = j.optDouble(key, default).takeIf { it in 100.0..1_000_000.0 } ?: default
            val type = GoalType.entries.find { it.name == j.optString("goalType") }
            // It was once chosen in two places, for the character and for the calories.
            val worn = Look.decode(j.optString("look"))
            val sex = Sex.entries.find { it.name == j.optString("sex") && it != Sex.Unsaid } ?: when (worn[Pick.Sex]) { 0 -> Sex.Female; 1 -> Sex.Male; else -> Sex.Unsaid }
            val from = whole("remindFrom", d.reminder.startHour, 0..22)
            return Settings(
                flag("mile", d.mile), flag("speed", d.speed), flag("fahrenheit", d.fahrenheit), flag("pound", d.pound), flag("ounce", d.ounce),
                j.optString("language").takeIf { it in Languages } ?: "",
                flag("h12", d.h12), flag("sundayFirst", d.sundayFirst),
                City.entries.find { it.name == j.optString("city") },
                Dst.entries.find { it.name == j.optString("dst") } ?: d.dst,
                if (j.has("animation")) j.optBoolean("animation") else null,
                j.optDouble("weightKg", d.weightKg).takeIf { it in 20.0..300.0 } ?: d.weightKg,
                whole("heightCm", d.heightCm, 120..220), whole("age", d.age, 10..100), sex,
                meters("dayMeters", d.dayMeters), meters("weekMeters", d.weekMeters), whole("weekRuns", d.weekRuns, 1..14),
                whole("maxRest", d.maxRest, 0..7), whole("waterGoal", d.waterGoal, 500..10_000),
                WaterReminder(
                    flag("remind", d.reminder.on), whole("remindEvery", d.reminder.everyHours, 1..12), from,
                    whole("remindTo", d.reminder.endHour, from + 1..23), flag("remindAfterRun", d.reminder.afterRun),
                ),
                worn.of(sex), KeyTheme.decode(j.optString("theme")), Stage.decode(j.optString("stage")),
                if (type == null) d.goal else Goal(type, j.optDouble("goalValue").takeIf { it > 0 }),
                j.optString("seenWeek"), whole("duck", d.duck, 0..100),
                ScreenSize.entries.find { it.name == j.optString("size") } ?: d.size, j.optString("toldWeek"),
                TurnPace.entries.find { it.name == j.optString("turnPace") } ?: d.turnPace,
                j.optBoolean("firstPerson", d.firstPerson), j.optBoolean("runFolded", d.runFolded), j.optBoolean("otherApp", d.otherApp), Trail.of(j.optString("trail")), j.optString("seenDay"), j.optString("toldDay"), j.optBoolean("dayReport", d.dayReport),
                AppStyle.entries.find { it.name == j.optString("style") } ?: d.style,
                Backdrop.entries.find { it.name == j.optString("backdrop") } ?: d.backdrop,
                j.optString("name"),
                // Versions without a setup wrote nothing about it. Whoever used them does not need it any more.
                flag("welcomed", j.length() > 0), flag("tips", d.tips), j.optString("toured").split(',').filterTo(LinkedHashSet()) { it.isNotEmpty() },
                flag("updates", d.updates), j.optString("toldVersion"), j.optString("updating"), flag("mobileData", d.mobileData),
            )
        }

        val Languages = listOf("en", "tr", "de", "es")
    }
}

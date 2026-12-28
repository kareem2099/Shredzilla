package com.FreeRave.shredzilla.community

import com.FreeRave.shredzilla.localization.catalogText
import com.FreeRave.shredzilla.localization.catalogTextInEveryLanguage
import com.FreeRave.shredzilla.models.exerciseCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * What people call an exercise, whatever language the app is in: someone using it in English may
 * still type "سكوات", and that is Squat.
 */
internal object ExerciseNames {
    /** Gym names that differ from our own translation, mostly the English one written in Arabic letters. */
    private val spoken: Map<String, List<String>> = mapOf(
        "Squat" to listOf("اسكوات", "باربل سكوات", "قرفصاء"),
        "Leg Press" to listOf("ليج برس", "مكبس رجل"),
        "Leg Extension" to listOf("ليج اكستنشن", "ليج اكستنشين"),
        "Leg Curl" to listOf("ليج كيرل"),
        "Romanian Deadlift" to listOf("RDL", "ديدليفت روماني", "ديد ليفت روماني", "رومانيان ديدليفت"),
        "Lunge" to listOf("لانج", "لانجز", "طعن"),
        "Hip Thrust" to listOf("هيب ثرست", "هيب ثراست"),
        "Calf Raise" to listOf("سمانة", "كالف ريز"),
        "Bench Press" to listOf("Bench", "بنش", "بنش برس", "بينش برس", "بنش بار"),
        "Incline Bench Press" to listOf("بنش عالي", "بنش مائل", "انكلاين بنش", "انكلاين بنش برس"),
        "Chest Fly" to listOf("تفتيح", "فلاي صدر"),
        "Cable Crossover" to listOf("كروس اوفر", "كروس"),
        "Dips" to listOf("ديبس"),
        "Push-Up" to listOf("بوش اب"),
        "Lat Pulldown" to listOf("لات بول داون", "بول داون", "سحب عالي"),
        "Pull-Up" to listOf("بول اب"),
        "Seated Row" to listOf("سحب ارضي", "سيتد رو"),
        "T-Bar Row" to listOf("تي بار"),
        "Barbell Row" to listOf("باربل رو", "بنت اوفر"),
        "One-Arm Dumbbell Row" to listOf("منشار", "منشار دمبل"),
        "Deadlift" to listOf("ديدليفت", "ديد ليفت", "ديدلفت"),
        "Overhead Press" to listOf("OHP", "اوفر هيد برس", "اوفرهيد برس"),
        "Lateral Raise" to listOf("رفرفة", "رفرفة جانبي", "لاتيرال ريز"),
        "Rear Delt Fly" to listOf("رفرفة خلفي"),
        "Face Pull" to listOf("فيس بول"),
        "Front Raise" to listOf("رفرفة امامي"),
        "Shrug" to listOf("شراجز", "ترابيس"),
        "Bicep Curl" to listOf("بايسبس كيرل"),
        "Preacher Curl" to listOf("بريتشر كيرل", "بايسبس ارتكاز"),
        "Hammer Curl" to listOf("هامر", "هامر كيرل", "شاكوش"),
        "Tricep Pushdown" to listOf("بوش داون", "ترايسبس كابل"),
        "Front Squat" to listOf("فرونت سكوات"),
        "Goblet Squat" to listOf("جوبلت سكوات"),
        "Smith Machine Squat" to listOf("سكوات سميث", "سميث سكوات"),
        "Box Squat" to listOf("بوكس سكوات"),
        "Sumo Squat" to listOf("سومو سكوات"),
        "Dumbbell Squat" to listOf("دمبل سكوات"),
        "Bodyweight Squat" to listOf("سكوات بدون وزن"),
        "Jump Squat" to listOf("جامب سكوات"),
        "Pistol Squat" to listOf("بيستول سكوات"),
        "Split Squat" to listOf("سبليت سكوات"),
        "Walking Lunge" to listOf("لانجز ماشي", "ووكينج لانج", "ووكينج لانجز"),
        "Reverse Lunge" to listOf("ريفيرس لانج"),
        "Dumbbell Lunge" to listOf("لانجز دمبل"),
        "Side Lunge" to listOf("سايد لانج"),
        "Step-Up" to listOf("ستيب اب"),
        "Sumo Deadlift" to listOf("سومو ديدليفت", "ديدليفت سومو"),
        "Stiff-Leg Deadlift" to listOf("ديدليفت رجل مفرودة", "ستيف ليج ديدليفت"),
        "Dumbbell Romanian Deadlift" to listOf("ديدليفت روماني دمبل"),
        "Lying Leg Curl" to listOf("ليج كيرل نايم"),
        "Leg Press Calf Raise" to listOf("سمانة ليج برس"),
        "Wall Sit" to listOf("وول سيت"),
        "Good Morning" to listOf("جود مورنينج بالبار"),
        "Decline Bench Press" to listOf("ديكلاين بنش", "ديكلاين بنش برس", "بنش نازل"),
        "Smith Machine Bench Press" to listOf("بنش سميث"),
        "Smith Machine Incline Press" to listOf("بنش عالي سميث"),
        "Pec Deck" to listOf("فراشة", "بيك ديك", "فراشة صدر"),
        "Dumbbell Fly" to listOf("تفتيح دمبل"),
        "Incline Dumbbell Fly" to listOf("تفتيح دمبل عالي"),
        "Dumbbell Floor Press" to listOf("فلور برس"),
        "Chin-Up" to listOf("تشين اب"),
        "Wide-Grip Lat Pulldown" to listOf("سحب عالي واسع"),
        "Machine Row" to listOf("سحب ظهر جهاز"),
        "Dumbbell Row" to listOf("دمبل رو"),
        "Dumbbell Pullover" to listOf("بول اوفر"),
        "Rack Pull" to listOf("راك بول"),
        "Trap Bar Deadlift" to listOf("هيكس بار", "Hex Bar Deadlift"),
        "Arnold Press" to listOf("ارنولد", "ارنولد برس"),
        "Seated Barbell Shoulder Press" to listOf("كتف بار امامي"),
        "Smith Machine Shoulder Press" to listOf("كتف سميث"),
        "Push Press" to listOf("بوش برس"),
        "Landmine Press" to listOf("لاندماين برس"),
        "Pike Push-Up" to listOf("بايك بوش اب"),
        "Machine Lateral Raise" to listOf("رفرفة جهاز"),
        "Cable Front Raise" to listOf("رفرفة امامي كابل"),
        "Reverse Pec Deck" to listOf("فراشة عكسي", "فراشة خلفي"),
        "Upright Row" to listOf("ابرايت رو", "سحب للذقن"),
        "Barbell Shrug" to listOf("ترابيس بار"),
        "Dumbbell Curl" to listOf("باي دمبل", "دمبل كيرل"),
        "Barbell Curl" to listOf("باي بار", "باربل كيرل"),
        "EZ-Bar Curl" to listOf("بار زجزاج"),
        "Cable Hammer Curl" to listOf("هامر كابل", "هامر حبل"),
        "Machine Preacher Curl" to listOf("ارتكاز جهاز"),
        "Dumbbell Preacher Curl" to listOf("ارتكاز دمبل"),
        "Rope Pushdown" to listOf("ترايسبس حبل"),
        "Dumbbell Kickback" to listOf("ترايسبس كيك باك"),
        "Bench Dips" to listOf("بنش ديبس"),
        "Diamond Push-Up" to listOf("دايموند بوش اب"),
        "Machine Tricep Extension" to listOf("ترايسبس جهاز"),
        "Machine Dips" to listOf("ديبس جهاز"),
        "Reverse Curl" to listOf("ريفيرس كيرل"),
        "Dead Hang" to listOf("ديد هانج"),
        "Hand Gripper" to listOf("جريبر"),
        "Side Plank" to listOf("سايد بلانك"),
        "Lying Leg Raise" to listOf("ليج ريز"),
        "Sit-Up" to listOf("تمرين المعدة"),
        "Bicycle Crunch" to listOf("بايسيكل كرنش"),
        "Machine Crunch" to listOf("بطن جهاز"),
        "Mountain Climber" to listOf("ماونتن كلايمر"),
        "Cable Woodchopper" to listOf("وود شوبر")
    )

    private val builtInKeys = ConcurrentHashMap<String, List<String>>()

    /** Reads every name once, off the main thread, so the first letter typed in a search doesn't wait for it. */
    suspend fun prepare() = withContext(Dispatchers.Default) {
        exerciseCatalog.forEach { group -> group.exercises.forEach(::keysOfBuiltIn) }
    }

    /** Lookup keys of every name the built-in exercise [name] goes by, its own first. */
    fun keysOfBuiltIn(name: String): List<String> = builtInKeys.getOrPut(name) {
        (listOf(name) + catalogTextInEveryLanguage(name) + spoken[name].orEmpty())
            .map(::normalizeExerciseLookupKey).filter { it.isNotEmpty() }.distinct()
    }

    /**
     * Whether the search [query] finds [name]. Any part of the name counts in English and in the
     * app's language; in the others only the start of a word, so a few Latin letters typed in
     * English don't bring up German or French names.
     */
    fun matchesSearch(name: String, query: String): Boolean {
        if (name.contains(query, ignoreCase = true) || catalogText(name).contains(query, ignoreCase = true)) return true
        val key = normalizeExerciseLookupKey(query)
        if (key.isEmpty() || (key.length < 4 && key.all { it.code < 0x250 })) return false
        val keys = keysOfBuiltIn(name) + ExerciseCatalogRegistry.communityNames(name).map(::normalizeExerciseLookupKey)
        return keys.any { it.startsWith(key) || it.contains(" $key") }
    }
}

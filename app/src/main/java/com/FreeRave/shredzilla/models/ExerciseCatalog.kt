package com.FreeRave.shredzilla.models

/** One muscle group's exercises in the "Add exercise" catalog. */
data class CatalogGroup(val muscle: String, val exercises: List<String>)

/**
 * The 200 built-in gym exercises to add with a tap. Names shared with [workoutPrograms] are spelled the
 * same, so they map to the same exercise id. Anything missing can still be created by name.
 * After a change here, run scripts/export-exercises.py so the review page on DotSuite knows about it.
 */
val exerciseCatalog = listOf(
    CatalogGroup(
        "Legs",
        listOf(
            "Squat", "Leg Press", "Hack Squat", "Leg Extension", "Leg Curl", "Seated Leg Curl", "Romanian Deadlift",
            "Bulgarian Split Squat", "Lunge", "Hip Thrust", "Glute Bridge", "Glute Kickback", "Hip Abduction",
            "Hip Adduction", "Calf Raise", "Seated Calf Raise", "Single-Leg Press", "Single-Leg Extension",
            "Single-Leg Curl",
            "Front Squat", "Goblet Squat", "Smith Machine Squat", "Box Squat", "Sumo Squat", "Dumbbell Squat",
            "Bodyweight Squat", "Jump Squat", "Pistol Squat", "Split Squat", "Walking Lunge", "Reverse Lunge",
            "Dumbbell Lunge", "Side Lunge", "Step-Up", "Sumo Deadlift", "Stiff-Leg Deadlift",
            "Dumbbell Romanian Deadlift", "Single-Leg Romanian Deadlift", "Lying Leg Curl", "Nordic Curl",
            "Cable Pull-Through", "Cable Glute Kickback", "Leg Press Calf Raise", "Single-Leg Calf Raise",
            "Wall Sit", "Good Morning"
        )
    ),
    CatalogGroup(
        "Chest",
        listOf(
            "Bench Press", "Incline Bench Press", "Dumbbell Bench Press", "Incline Dumbbell Press",
            "Machine Chest Press", "Incline Machine Press", "Chest Fly", "Cable Crossover", "Dips", "Push-Up",
            "Decline Bench Press", "Smith Machine Bench Press", "Smith Machine Incline Press", "Pec Deck",
            "Dumbbell Fly", "Incline Dumbbell Fly", "Low-to-High Cable Fly", "High-to-Low Cable Fly",
            "Cable Chest Press", "Dumbbell Floor Press", "Assisted Dips", "Weighted Dips", "Incline Push-Up",
            "Decline Push-Up", "Knee Push-Up"
        )
    ),
    CatalogGroup(
        "Back",
        listOf(
            "Lat Pulldown", "Close-Grip Lat Pulldown", "Pull-Up", "Seated Row", "Close-Grip Row", "Wide-Grip Row",
            "T-Bar Row", "Barbell Row", "One-Arm Dumbbell Row", "Straight-Arm Pulldown", "Deadlift",
            "Back Extension",
            "Chin-Up", "Assisted Pull-Up", "Neutral-Grip Pull-Up", "Weighted Pull-Up", "Wide-Grip Lat Pulldown",
            "Reverse-Grip Lat Pulldown", "Single-Arm Lat Pulldown", "Chest-Supported Row", "Machine Row",
            "Pendlay Row", "Inverted Row", "Dumbbell Row", "Single-Arm Cable Row", "Seal Row", "Dumbbell Pullover",
            "Rack Pull", "Trap Bar Deadlift", "Superman", "Reverse Hyperextension"
        )
    ),
    CatalogGroup(
        "Shoulders",
        listOf(
            "Overhead Press", "Machine Shoulder Press", "Dumbbell Shoulder Press", "Lateral Raise",
            "Seated Lateral Raise", "Cable Lateral Raise", "Rear Delt Fly", "Face Pull", "Front Raise", "Shrug",
            "Dumbbell Shrug",
            "Arnold Press", "Seated Barbell Shoulder Press", "Smith Machine Shoulder Press", "Push Press",
            "Landmine Press", "Pike Push-Up", "Handstand Push-Up", "Machine Lateral Raise", "Cable Front Raise",
            "Plate Front Raise", "Reverse Pec Deck", "Cable Rear Delt Fly", "Upright Row", "Barbell Shrug",
            "Y-Raise", "Cable External Rotation"
        )
    ),
    CatalogGroup(
        "Biceps",
        listOf(
            "Bicep Curl", "Preacher Curl", "Incline Dumbbell Curl", "Hammer Curl", "Cable Curl",
            "Concentration Curl",
            "Dumbbell Curl", "Barbell Curl", "EZ-Bar Curl", "Bayesian Curl", "Spider Curl", "Cable Hammer Curl",
            "Cross-Body Hammer Curl", "Machine Preacher Curl", "Dumbbell Preacher Curl", "High Cable Curl",
            "Zottman Curl", "Single-Arm Cable Curl"
        )
    ),
    CatalogGroup(
        "Triceps",
        listOf(
            "Tricep Pushdown", "Overhead Tricep Extension", "Skull Crusher", "Close-Grip Bench Press",
            "Single-Arm Pushdown",
            "Rope Pushdown", "Cable Overhead Extension", "Dumbbell Kickback", "Cable Tricep Kickback", "Bench Dips",
            "JM Press", "Diamond Push-Up", "Dumbbell Skull Crusher", "Reverse-Grip Pushdown",
            "Machine Tricep Extension", "Machine Dips"
        )
    ),
    CatalogGroup(
        "Forearms",
        listOf(
            "Wrist Curl", "Reverse Wrist Curl", "Farmer's Walk",
            "Reverse Curl", "Dead Hang", "Wrist Roller", "Behind-the-Back Wrist Curl", "Cable Wrist Curl",
            "Hand Gripper", "Suitcase Carry"
        )
    ),
    CatalogGroup(
        "Core",
        listOf(
            "Cable Crunch", "Pallof Press", "Plank", "Hanging Leg Raise", "Crunch", "Ab Wheel Rollout",
            "Russian Twist",
            "Side Plank", "Lying Leg Raise", "Hanging Knee Raise", "Captain's Chair Leg Raise", "Sit-Up",
            "Decline Sit-Up", "Bicycle Crunch", "Reverse Crunch", "Machine Crunch", "Oblique Crunch", "V-Up",
            "Dead Bug", "Bird Dog", "Hollow Hold", "Mountain Climber", "Flutter Kicks", "Toes-to-Bar",
            "Cable Woodchopper", "Dumbbell Side Bend", "Heel Taps"
        )
    )
)

/** The catalog's spelling of an exercise id, e.g. "leg_press" -> "Leg Press", or null for custom ones. */
fun catalogNameForId(id: String): String? =
    exerciseCatalog.asSequence().flatMap { it.exercises }.find { exerciseIdOf(it) == id }
        ?: com.FreeRave.shredzilla.community.ExerciseCatalogRegistry.catalogNameForId(id)

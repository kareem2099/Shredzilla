package com.FreeRave.shredzilla.localization

import com.FreeRave.shredzilla.R

/** Names of the built-in exercises added in 2.0.2; the first 73 are in [catalogText]'s own list. */
internal fun exerciseNameResource(name: String): Int? = when (name) {
    // Legs
    "Front Squat" -> R.string.exercise_front_squat
    "Goblet Squat" -> R.string.exercise_goblet_squat
    "Smith Machine Squat" -> R.string.exercise_smith_machine_squat
    "Box Squat" -> R.string.exercise_box_squat
    "Sumo Squat" -> R.string.exercise_sumo_squat
    "Dumbbell Squat" -> R.string.exercise_dumbbell_squat
    "Bodyweight Squat" -> R.string.exercise_bodyweight_squat
    "Jump Squat" -> R.string.exercise_jump_squat
    "Pistol Squat" -> R.string.exercise_pistol_squat
    "Split Squat" -> R.string.exercise_split_squat
    "Walking Lunge" -> R.string.exercise_walking_lunge
    "Reverse Lunge" -> R.string.exercise_reverse_lunge
    "Dumbbell Lunge" -> R.string.exercise_dumbbell_lunge
    "Side Lunge" -> R.string.exercise_side_lunge
    "Step-Up" -> R.string.exercise_step_up
    "Sumo Deadlift" -> R.string.exercise_sumo_deadlift
    "Stiff-Leg Deadlift" -> R.string.exercise_stiff_leg_deadlift
    "Dumbbell Romanian Deadlift" -> R.string.exercise_dumbbell_romanian_deadlift
    "Single-Leg Romanian Deadlift" -> R.string.exercise_single_leg_romanian_deadlift
    "Lying Leg Curl" -> R.string.exercise_lying_leg_curl
    "Nordic Curl" -> R.string.exercise_nordic_curl
    "Cable Pull-Through" -> R.string.exercise_cable_pull_through
    "Cable Glute Kickback" -> R.string.exercise_cable_glute_kickback
    "Leg Press Calf Raise" -> R.string.exercise_leg_press_calf_raise
    "Single-Leg Calf Raise" -> R.string.exercise_single_leg_calf_raise
    "Wall Sit" -> R.string.exercise_wall_sit
    "Good Morning" -> R.string.exercise_good_morning
    // Chest
    "Decline Bench Press" -> R.string.exercise_decline_bench_press
    "Smith Machine Bench Press" -> R.string.exercise_smith_machine_bench_press
    "Smith Machine Incline Press" -> R.string.exercise_smith_machine_incline_press
    "Pec Deck" -> R.string.exercise_pec_deck
    "Dumbbell Fly" -> R.string.exercise_dumbbell_fly
    "Incline Dumbbell Fly" -> R.string.exercise_incline_dumbbell_fly
    "Low-to-High Cable Fly" -> R.string.exercise_low_to_high_cable_fly
    "High-to-Low Cable Fly" -> R.string.exercise_high_to_low_cable_fly
    "Cable Chest Press" -> R.string.exercise_cable_chest_press
    "Dumbbell Floor Press" -> R.string.exercise_dumbbell_floor_press
    "Assisted Dips" -> R.string.exercise_assisted_dips
    "Weighted Dips" -> R.string.exercise_weighted_dips
    "Incline Push-Up" -> R.string.exercise_incline_push_up
    "Decline Push-Up" -> R.string.exercise_decline_push_up
    "Knee Push-Up" -> R.string.exercise_knee_push_up
    // Back
    "Chin-Up" -> R.string.exercise_chin_up
    "Assisted Pull-Up" -> R.string.exercise_assisted_pull_up
    "Neutral-Grip Pull-Up" -> R.string.exercise_neutral_grip_pull_up
    "Weighted Pull-Up" -> R.string.exercise_weighted_pull_up
    "Wide-Grip Lat Pulldown" -> R.string.exercise_wide_grip_lat_pulldown
    "Reverse-Grip Lat Pulldown" -> R.string.exercise_reverse_grip_lat_pulldown
    "Single-Arm Lat Pulldown" -> R.string.exercise_single_arm_lat_pulldown
    "Chest-Supported Row" -> R.string.exercise_chest_supported_row
    "Machine Row" -> R.string.exercise_machine_row
    "Pendlay Row" -> R.string.exercise_pendlay_row
    "Inverted Row" -> R.string.exercise_inverted_row
    "Dumbbell Row" -> R.string.exercise_dumbbell_row
    "Single-Arm Cable Row" -> R.string.exercise_single_arm_cable_row
    "Seal Row" -> R.string.exercise_seal_row
    "Dumbbell Pullover" -> R.string.exercise_dumbbell_pullover
    "Rack Pull" -> R.string.exercise_rack_pull
    "Trap Bar Deadlift" -> R.string.exercise_trap_bar_deadlift
    "Superman" -> R.string.exercise_superman
    "Reverse Hyperextension" -> R.string.exercise_reverse_hyperextension
    // Shoulders
    "Arnold Press" -> R.string.exercise_arnold_press
    "Seated Barbell Shoulder Press" -> R.string.exercise_seated_barbell_shoulder_press
    "Smith Machine Shoulder Press" -> R.string.exercise_smith_machine_shoulder_press
    "Push Press" -> R.string.exercise_push_press
    "Landmine Press" -> R.string.exercise_landmine_press
    "Pike Push-Up" -> R.string.exercise_pike_push_up
    "Handstand Push-Up" -> R.string.exercise_handstand_push_up
    "Machine Lateral Raise" -> R.string.exercise_machine_lateral_raise
    "Cable Front Raise" -> R.string.exercise_cable_front_raise
    "Plate Front Raise" -> R.string.exercise_plate_front_raise
    "Reverse Pec Deck" -> R.string.exercise_reverse_pec_deck
    "Cable Rear Delt Fly" -> R.string.exercise_cable_rear_delt_fly
    "Upright Row" -> R.string.exercise_upright_row
    "Barbell Shrug" -> R.string.exercise_barbell_shrug
    "Y-Raise" -> R.string.exercise_y_raise
    "Cable External Rotation" -> R.string.exercise_cable_external_rotation
    // Biceps
    "Dumbbell Curl" -> R.string.exercise_dumbbell_curl
    "Barbell Curl" -> R.string.exercise_barbell_curl
    "EZ-Bar Curl" -> R.string.exercise_ez_bar_curl
    "Bayesian Curl" -> R.string.exercise_bayesian_curl
    "Spider Curl" -> R.string.exercise_spider_curl
    "Cable Hammer Curl" -> R.string.exercise_cable_hammer_curl
    "Cross-Body Hammer Curl" -> R.string.exercise_cross_body_hammer_curl
    "Machine Preacher Curl" -> R.string.exercise_machine_preacher_curl
    "Dumbbell Preacher Curl" -> R.string.exercise_dumbbell_preacher_curl
    "High Cable Curl" -> R.string.exercise_high_cable_curl
    "Zottman Curl" -> R.string.exercise_zottman_curl
    "Single-Arm Cable Curl" -> R.string.exercise_single_arm_cable_curl
    // Triceps
    "Rope Pushdown" -> R.string.exercise_rope_pushdown
    "Cable Overhead Extension" -> R.string.exercise_cable_overhead_extension
    "Dumbbell Kickback" -> R.string.exercise_dumbbell_kickback
    "Cable Tricep Kickback" -> R.string.exercise_cable_tricep_kickback
    "Bench Dips" -> R.string.exercise_bench_dips
    "JM Press" -> R.string.exercise_jm_press
    "Diamond Push-Up" -> R.string.exercise_diamond_push_up
    "Dumbbell Skull Crusher" -> R.string.exercise_dumbbell_skull_crusher
    "Reverse-Grip Pushdown" -> R.string.exercise_reverse_grip_pushdown
    "Machine Tricep Extension" -> R.string.exercise_machine_tricep_extension
    "Machine Dips" -> R.string.exercise_machine_dips
    // Forearms
    "Reverse Curl" -> R.string.exercise_reverse_curl
    "Dead Hang" -> R.string.exercise_dead_hang
    "Wrist Roller" -> R.string.exercise_wrist_roller
    "Behind-the-Back Wrist Curl" -> R.string.exercise_behind_the_back_wrist_curl
    "Cable Wrist Curl" -> R.string.exercise_cable_wrist_curl
    "Hand Gripper" -> R.string.exercise_hand_gripper
    "Suitcase Carry" -> R.string.exercise_suitcase_carry
    // Core
    "Side Plank" -> R.string.exercise_side_plank
    "Lying Leg Raise" -> R.string.exercise_lying_leg_raise
    "Hanging Knee Raise" -> R.string.exercise_hanging_knee_raise
    "Captain's Chair Leg Raise" -> R.string.exercise_captains_chair_leg_raise
    "Sit-Up" -> R.string.exercise_sit_up
    "Decline Sit-Up" -> R.string.exercise_decline_sit_up
    "Bicycle Crunch" -> R.string.exercise_bicycle_crunch
    "Reverse Crunch" -> R.string.exercise_reverse_crunch
    "Machine Crunch" -> R.string.exercise_machine_crunch
    "Oblique Crunch" -> R.string.exercise_oblique_crunch
    "V-Up" -> R.string.exercise_v_up
    "Dead Bug" -> R.string.exercise_dead_bug
    "Bird Dog" -> R.string.exercise_bird_dog
    "Hollow Hold" -> R.string.exercise_hollow_hold
    "Mountain Climber" -> R.string.exercise_mountain_climber
    "Flutter Kicks" -> R.string.exercise_flutter_kicks
    "Toes-to-Bar" -> R.string.exercise_toes_to_bar
    "Cable Woodchopper" -> R.string.exercise_cable_woodchopper
    "Dumbbell Side Bend" -> R.string.exercise_dumbbell_side_bend
    "Heel Taps" -> R.string.exercise_heel_taps
    else -> null
}

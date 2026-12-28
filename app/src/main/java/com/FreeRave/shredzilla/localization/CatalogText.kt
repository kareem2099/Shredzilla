package com.FreeRave.shredzilla.localization

import com.FreeRave.shredzilla.R

/** Display-only translations of canonical built-in data. Stored keys and user text are preserved. */
fun catalogText(value: String?): String {
    if (value == null) return ""
    val resource = catalogResource(value)
        ?: return com.FreeRave.shredzilla.community.ExerciseCatalogRegistry
            .localizedCommunityName(value, AppText.locale.language) ?: value
    return AppText.catalog(resource, value)
}

/** A built-in name in every language the app has; empty for anything that isn't built in. */
internal fun catalogTextInEveryLanguage(value: String): List<String> =
    catalogResource(value)?.let(AppText::everyLanguage).orEmpty()

internal fun catalogResource(value: String): Int? =
    when (value) {
        "Sets" -> R.string.text_sets
        "Workout" -> R.string.text_workout
        "Today" -> R.string.text_today
        "Progress" -> R.string.text_progress
        "Settings" -> R.string.text_settings
        "Detailed" -> R.string.text_detailed
        "Next set, today's sets, what's next and your totals, with three buttons" -> R.string.text_next_set_today_s_sets_what_s_next_and_your_totals_with_three_butt
        "Compact" -> R.string.text_compact
        "One line and two buttons. Just log and go" -> R.string.text_one_line_and_two_buttons_just_log_and_go
        "Rest focus" -> R.string.text_rest_focus
        "The rest countdown up front, with Log, +1 rep and Skip rest" -> R.string.text_the_rest_countdown_up_front_with_log_1_rep_and_skip_rest
        "Progress bar" -> R.string.text_progress_bar
        "A bar across the whole workout. On Android 16 it's a live chip in the status bar" -> R.string.text_a_bar_across_the_whole_workout_on_android_16_it_s_a_live_chip_in
        "Built to be cute 💕" -> R.string.text_built_to_be_cute
        "Built to be a beast 💪" -> R.string.text_built_to_be_a_beast
        "1 min" -> R.string.text_1_min
        "Quick workouts" -> R.string.text_quick_workouts
        "More sets, less joint stress" -> R.string.text_more_sets_less_joint_stress
        "2 min" -> R.string.text_2_min
        "Build muscle" -> R.string.text_build_muscle
        "Get toned and bigger" -> R.string.text_get_toned_and_bigger
        "5 min" -> R.string.text_5_min
        "Increase strength" -> R.string.text_increase_strength
        "Maximise muscular power" -> R.string.text_maximise_muscular_power
        "Once a week" -> R.string.text_once_a_week
        "2 times per week" -> R.string.text_2_times_per_week
        "3 times per week" -> R.string.text_3_times_per_week
        "4 times per week" -> R.string.text_4_times_per_week
        "5 times per week" -> R.string.text_5_times_per_week
        "6 times per week" -> R.string.text_6_times_per_week
        "Every day" -> R.string.text_every_day
        "Pre-workout shot" -> R.string.text_pre_workout_shot
        "A quick boost for the next update" -> R.string.text_a_quick_boost_for_the_next_update
        "Protein scoop" -> R.string.text_protein_scoop
        "Keeps the features growing" -> R.string.text_keeps_the_features_growing
        "Creatine tub" -> R.string.text_creatine_tub
        "A month of fuel for DotShredzilla" -> R.string.text_a_month_of_fuel_for_dotshredzilla
        "Never" -> R.string.text_never
        "Light" -> R.string.text_light
        "Bright glass, easy in daylight" -> R.string.text_bright_glass_easy_in_daylight
        "Dark" -> R.string.text_dark
        "Deep glass, easy on the eyes" -> R.string.text_deep_glass_easy_on_the_eyes
        "System default" -> R.string.text_system_default
        "Follow your phone's setting" -> R.string.text_follow_your_phone_s_setting
        "Kilograms" -> R.string.text_kilograms
        "A 20 kg plate · 60 kg × 10" -> R.string.text_a_20_kg_plate_60_kg_10
        "Pounds" -> R.string.text_pounds
        "A 45 lb plate · 135 lb × 10" -> R.string.text_a_45_lb_plate_135_lb_10
        "Centimetres" -> R.string.text_centimetres
        "Arm 38.5 cm · waist 82 cm" -> R.string.text_arm_38_5_cm_waist_82_cm
        "Inches" -> R.string.text_inches
        "Arm 15.2 in · waist 32.3 in" -> R.string.text_arm_15_2_in_waist_32_3_in
        "Legs" -> R.string.catalog_legs
        "Squat" -> R.string.catalog_squat
        "Leg Press" -> R.string.catalog_leg_press
        "Hack Squat" -> R.string.catalog_hack_squat
        "Leg Extension" -> R.string.catalog_leg_extension
        "Leg Curl" -> R.string.catalog_leg_curl
        "Seated Leg Curl" -> R.string.catalog_seated_leg_curl
        "Romanian Deadlift" -> R.string.catalog_romanian_deadlift
        "Bulgarian Split Squat" -> R.string.catalog_bulgarian_split_squat
        "Lunge" -> R.string.catalog_lunge
        "Hip Thrust" -> R.string.catalog_hip_thrust
        "Glute Bridge" -> R.string.catalog_glute_bridge
        "Glute Kickback" -> R.string.catalog_glute_kickback
        "Hip Abduction" -> R.string.catalog_hip_abduction
        "Hip Adduction" -> R.string.catalog_hip_adduction
        "Calf Raise" -> R.string.catalog_calf_raise
        "Seated Calf Raise" -> R.string.catalog_seated_calf_raise
        "Single-Leg Press" -> R.string.catalog_single_leg_press
        "Single-Leg Extension" -> R.string.catalog_single_leg_extension
        "Single-Leg Curl" -> R.string.catalog_single_leg_curl
        "Chest" -> R.string.catalog_chest
        "Bench Press" -> R.string.catalog_bench_press
        "Incline Bench Press" -> R.string.catalog_incline_bench_press
        "Dumbbell Bench Press" -> R.string.catalog_dumbbell_bench_press
        "Incline Dumbbell Press" -> R.string.catalog_incline_dumbbell_press
        "Machine Chest Press" -> R.string.catalog_machine_chest_press
        "Incline Machine Press" -> R.string.catalog_incline_machine_press
        "Chest Fly" -> R.string.catalog_chest_fly
        "Cable Crossover" -> R.string.catalog_cable_crossover
        "Dips" -> R.string.catalog_dips
        "Push-Up" -> R.string.catalog_push_up
        "Lat Pulldown" -> R.string.catalog_lat_pulldown
        "Close-Grip Lat Pulldown" -> R.string.catalog_close_grip_lat_pulldown
        "Pull-Up" -> R.string.catalog_pull_up
        "Seated Row" -> R.string.catalog_seated_row
        "Close-Grip Row" -> R.string.catalog_close_grip_row
        "Wide-Grip Row" -> R.string.catalog_wide_grip_row
        "T-Bar Row" -> R.string.catalog_t_bar_row
        "Barbell Row" -> R.string.catalog_barbell_row
        "One-Arm Dumbbell Row" -> R.string.catalog_one_arm_dumbbell_row
        "Straight-Arm Pulldown" -> R.string.catalog_straight_arm_pulldown
        "Deadlift" -> R.string.catalog_deadlift
        "Back Extension" -> R.string.catalog_back_extension
        "Shoulders" -> R.string.catalog_shoulders
        "Shoulder Press" -> R.string.catalog_overhead_press
        "Cable Row" -> R.string.catalog_seated_row
        "Overhead Press" -> R.string.catalog_overhead_press
        "Machine Shoulder Press" -> R.string.catalog_machine_shoulder_press
        "Dumbbell Shoulder Press" -> R.string.catalog_dumbbell_shoulder_press
        "Lateral Raise" -> R.string.catalog_lateral_raise
        "Seated Lateral Raise" -> R.string.catalog_seated_lateral_raise
        "Cable Lateral Raise" -> R.string.catalog_cable_lateral_raise
        "Rear Delt Fly" -> R.string.catalog_rear_delt_fly
        "Face Pull" -> R.string.catalog_face_pull
        "Front Raise" -> R.string.catalog_front_raise
        "Shrug" -> R.string.catalog_shrug
        "Dumbbell Shrug" -> R.string.catalog_dumbbell_shrug
        "Biceps" -> R.string.catalog_biceps
        "Bicep Curl" -> R.string.catalog_bicep_curl
        "Preacher Curl" -> R.string.catalog_preacher_curl
        "Incline Dumbbell Curl" -> R.string.catalog_incline_dumbbell_curl
        "Hammer Curl" -> R.string.catalog_hammer_curl
        "Cable Curl" -> R.string.catalog_cable_curl
        "Concentration Curl" -> R.string.catalog_concentration_curl
        "Triceps" -> R.string.catalog_triceps
        "Tricep Pushdown" -> R.string.catalog_tricep_pushdown
        "Overhead Tricep Extension" -> R.string.catalog_overhead_tricep_extension
        "Skull Crusher" -> R.string.catalog_skull_crusher
        "Close-Grip Bench Press" -> R.string.catalog_close_grip_bench_press
        "Single-Arm Pushdown" -> R.string.catalog_single_arm_pushdown
        "Forearms" -> R.string.catalog_forearms
        "Wrist Curl" -> R.string.catalog_wrist_curl
        "Reverse Wrist Curl" -> R.string.catalog_reverse_wrist_curl
        "Farmer's Walk" -> R.string.catalog_farmer_s_walk
        "Core" -> R.string.catalog_core
        "Cable Crunch" -> R.string.catalog_cable_crunch
        "Pallof Press" -> R.string.catalog_pallof_press
        "Plank" -> R.string.catalog_plank
        "Hanging Leg Raise" -> R.string.catalog_hanging_leg_raise
        "Crunch" -> R.string.catalog_crunch
        "Ab Wheel Rollout" -> R.string.catalog_ab_wheel_rollout
        "Russian Twist" -> R.string.catalog_russian_twist
        "Normal" -> R.string.catalog_normal
        "Rest-pause" -> R.string.catalog_rest_pause
        "Drop set" -> R.string.catalog_drop_set
        "To failure" -> R.string.catalog_to_failure
        "Left" -> R.string.catalog_left
        "Right" -> R.string.catalog_right
        "A compound exercise that targets the pectoralis major, anterior deltoids, and triceps. Lie on a bench with feet flat on the floor. Grip the barbell slightly wider than shoulder-width. Lower the bar to your mid-chest and press it back up." -> R.string.catalog_a_compound_exercise_that_targets_the_pectoralis_major_anterior_deltoid
        "Barbell" -> R.string.catalog_barbell
        "Bench" -> R.string.catalog_bench
        "Intermediate" -> R.string.catalog_intermediate
        "A compound exercise that primarily targets the quadriceps, hamstrings, and glutes. Stand with feet shoulder-width apart, barbell resting on your upper back. Lower your hips as if sitting in a chair, keeping your back straight and chest up. Go as low as comfortable and return to the starting position." -> R.string.catalog_a_compound_exercise_that_primarily_targets_the_quadriceps_hamstrings_a
        "Quadriceps" -> R.string.catalog_quadriceps
        "Hamstrings" -> R.string.catalog_hamstrings
        "Glutes" -> R.string.catalog_glutes
        "Squat Rack (optional)" -> R.string.catalog_squat_rack_optional
        "A compound exercise that works multiple muscle groups, including the back, legs, and core. Stand with mid-foot under the barbell. Bend at the hips and knees to grip the bar, keeping your back straight. Lift the bar by extending your hips and knees, keeping the bar close to your body." -> R.string.catalog_a_compound_exercise_that_works_multiple_muscle_groups_including_the_ba
        "Traps" -> R.string.catalog_traps
        "Advanced" -> R.string.catalog_advanced
        "An upper-body compound exercise that targets the latissimus dorsi, biceps, and forearms. Hang from a pull-up bar with an overhand grip, slightly wider than shoulder-width. Pull your body up until your chin is over the bar. Lower yourself slowly." -> R.string.catalog_an_upper_body_compound_exercise_that_targets_the_latissimus_dorsi_bice
        "Lats" -> R.string.catalog_lats
        "Upper Back" -> R.string.catalog_upper_back
        "Pull-up Bar" -> R.string.catalog_pull_up_bar
        "A bodyweight exercise that targets the chest, shoulders, and triceps. Start in a plank position with hands shoulder-width apart. Lower your body until your chest nearly touches the floor, then push back up." -> R.string.catalog_a_bodyweight_exercise_that_targets_the_chest_shoulders_and_triceps_sta
        "None" -> R.string.catalog_none
        "Beginner" -> R.string.catalog_beginner
        "More practice sets while you learn the movements" -> R.string.catalog_more_practice_sets_while_you_learn_the_movements
        "Solid volume with room to push harder" -> R.string.catalog_solid_volume_with_room_to_push_harder
        "Fewer sets, every one taken close to failure" -> R.string.catalog_fewer_sets_every_one_taken_close_to_failure
        "Full Body" -> R.string.catalog_full_body
        "Two alternating whole-body sessions. Great for starting out or busy weeks." -> R.string.catalog_two_alternating_whole_body_sessions_great_for_starting_out_or_busy_wee
        "Upper / Lower" -> R.string.catalog_upper_lower
        "Upper/Lower" -> R.string.catalog_upper_lower_1211
        "Each muscle twice a week with a simple upper and lower day." -> R.string.catalog_each_muscle_twice_a_week_with_a_simple_upper_and_lower_day
        "Upper" -> R.string.catalog_upper
        "Lower" -> R.string.catalog_lower
        "Push / Pull / Legs" -> R.string.catalog_push_pull_legs
        "Run it once (3 days) or twice (6 days) a week." -> R.string.catalog_run_it_once_3_days_or_twice_6_days_a_week
        "Push" -> R.string.catalog_push
        "Pull" -> R.string.catalog_pull
        "Body Part Split" -> R.string.catalog_body_part_split
        "Split" -> R.string.catalog_split
        "One focus per day for maximum attention on each muscle." -> R.string.catalog_one_focus_per_day_for_maximum_attention_on_each_muscle
        "Arms" -> R.string.catalog_arms
        "Glutes & Lower Focus" -> R.string.catalog_glutes_lower_focus
        "Two lower-body days built around the glutes, plus two upper days." -> R.string.catalog_two_lower_body_days_built_around_the_glutes_plus_two_upper_days
        "Lower A" -> R.string.catalog_lower_a
        "Upper A" -> R.string.catalog_upper_a
        "Lower B" -> R.string.catalog_lower_b
        "Upper B" -> R.string.catalog_upper_b
        "Home, No Equipment" -> R.string.catalog_home_no_equipment
        "Home" -> R.string.catalog_home
        "Bodyweight full-body sessions you can do anywhere." -> R.string.catalog_bodyweight_full_body_sessions_you_can_do_anywhere
        "Bodyweight Squat" -> R.string.catalog_bodyweight_squat
        "Pike Push-Up" -> R.string.catalog_pike_push_up
        "Arm (flexed)" -> R.string.catalog_arm_flexed
        "Arm (relaxed)" -> R.string.catalog_arm_relaxed
        "Forearm" -> R.string.catalog_forearm
        "Forearm (flexed)" -> R.string.catalog_forearm_flexed
        "Thigh" -> R.string.catalog_thigh
        "Calf" -> R.string.catalog_calf
        "Waist" -> R.string.catalog_waist
        "Waist (vacuum)" -> R.string.catalog_waist_vacuum
        "Weekly" -> R.string.catalog_weekly
        "Monthly" -> R.string.catalog_monthly
        "Events" -> R.string.catalog_events
        "Milestones" -> R.string.catalog_milestones
        "Training" -> R.string.catalog_training
        "Strength" -> R.string.catalog_strength
        "Consistency" -> R.string.catalog_consistency
        "Community" -> R.string.catalog_community
        "First rep" -> R.string.catalog_first_rep
        "Log your first set" -> R.string.catalog_log_your_first_set
        "First workout" -> R.string.catalog_first_workout
        "Finish a workout in workout mode" -> R.string.catalog_finish_a_workout_in_workout_mode
        "Ten strong" -> R.string.catalog_ten_strong
        "Train on 10 different days" -> R.string.catalog_train_on_10_different_days
        "Fifty" -> R.string.catalog_fifty
        "Train on 50 different days" -> R.string.catalog_train_on_50_different_days
        "Centurion" -> R.string.catalog_centurion
        "Train on 100 different days" -> R.string.catalog_train_on_100_different_days
        "Brick by brick" -> R.string.catalog_brick_by_brick
        "Log 500 working sets" -> R.string.catalog_log_500_working_sets
        "Built different" -> R.string.catalog_built_different
        "Log 2,500 working sets" -> R.string.catalog_log_2_500_working_sets
        "Split starter" -> R.string.catalog_split_starter
        "Add a ready-made split from Programs" -> R.string.catalog_add_a_ready_made_split_from_programs
        "Full split" -> R.string.catalog_full_split
        "Finish every day of a split in workout mode within a week" -> R.string.catalog_finish_every_day_of_a_split_in_workout_mode_within_a_week
        "Superset" -> R.string.catalog_superset
        "Link two exercises into a superset" -> R.string.catalog_link_two_exercises_into_a_superset
        "Left, right" -> R.string.catalog_left_right
        "Log a set one side at a time" -> R.string.catalog_log_a_set_one_side_at_a_time
        "Slow and controlled" -> R.string.catalog_slow_and_controlled
        "Log a set with a tempo" -> R.string.catalog_log_a_set_with_a_tempo
        "Weighted" -> R.string.catalog_weighted
        "Add weight to a bodyweight exercise" -> R.string.catalog_add_weight_to_a_bodyweight_exercise
        "Pocket logger" -> R.string.catalog_pocket_logger
        "Log a set from the workout notification" -> R.string.catalog_log_a_set_from_the_workout_notification
        "Early bird" -> R.string.catalog_early_bird
        "Log a set before 7 AM" -> R.string.catalog_log_a_set_before_7_am
        "Night owl" -> R.string.catalog_night_owl
        "Log a set after 10 PM" -> R.string.catalog_log_a_set_after_10_pm
        "New best" -> R.string.catalog_new_best
        "Beat a personal record" -> R.string.catalog_beat_a_personal_record
        "Record breaker" -> R.string.catalog_record_breaker
        "Beat 25 personal records" -> R.string.catalog_beat_25_personal_records
        "Ten tonnes" -> R.string.catalog_ten_tonnes
        "Move 10,000 kg in one day" -> R.string.catalog_move_10_000_kg_in_one_day
        "Goal getter" -> R.string.catalog_goal_getter
        "Hit your weekly goal" -> R.string.catalog_hit_your_weekly_goal
        "On a roll" -> R.string.catalog_on_a_roll
        "Hit your weekly goal 4 weeks in a row" -> R.string.catalog_hit_your_weekly_goal_4_weeks_in_a_row
        "Unstoppable" -> R.string.catalog_unstoppable
        "Hit your weekly goal 12 weeks in a row" -> R.string.catalog_hit_your_weekly_goal_12_weeks_in_a_row
        "Half a year" -> R.string.catalog_half_a_year
        "Hit your weekly goal 26 weeks in a row" -> R.string.catalog_hit_your_weekly_goal_26_weeks_in_a_row
        "Smart recovery" -> R.string.catalog_smart_recovery
        "Take a deload week" -> R.string.catalog_take_a_deload_week
        "Active recovery" -> R.string.badge_deload_trained_title
        "Log a workout during a deload week" -> R.string.badge_deload_trained_desc
        "Balanced athlete" -> R.string.badge_deload_3_title
        "Take 3 deload weeks" -> R.string.badge_deload_3_desc
        "Supercompensation" -> R.string.badge_deload_comeback_title
        "Beat a personal record within 2 weeks after a deload week" -> R.string.badge_deload_comeback_desc
        "Longevity master" -> R.string.badge_deload_6_title
        "Take 6 deload weeks" -> R.string.badge_deload_6_desc
        "Measured" -> R.string.catalog_measured
        "Log your first body measurements" -> R.string.catalog_log_your_first_body_measurements
        "Tracker" -> R.string.catalog_tracker
        "Log 10 measurement sessions" -> R.string.catalog_log_10_measurement_sessions
        "Three months on record" -> R.string.catalog_three_months_on_record
        "Keep measuring for 90 days" -> R.string.catalog_keep_measuring_for_90_days
        "Founding member" -> R.string.catalog_founding_member
        "One of the first 100 people to join DotShredzilla" -> R.string.catalog_one_of_the_first_100_people_to_join_dotshredzilla
        "Own DotShredzilla Pro for life" -> R.string.catalog_own_dotshredzilla_pro_for_life
        "Send a tip" -> R.string.catalog_send_a_tip
        "Big supporter" -> R.string.catalog_big_supporter
        "Send 3 tips" -> R.string.catalog_send_3_tips
        "Patron" -> R.string.catalog_patron
        "Send 10 tips" -> R.string.catalog_send_10_tips
        "Inferno" -> R.string.catalog_inferno
        "Ocean" -> R.string.catalog_ocean
        "Gold" -> R.string.catalog_gold
        "Volt" -> R.string.catalog_volt
        "Male" -> R.string.male
        "Female" -> R.string.female
        "Language" -> R.string.language
        "System language" -> R.string.system_language
        "Choose a language for the app" -> R.string.language_description
        "day" -> R.string.day_one
        "days" -> R.string.day_many
        "set" -> R.string.set_one
        "sets" -> R.string.set_many
        "exercise" -> R.string.exercise_one
        "exercises" -> R.string.exercise_many
        "workout" -> R.string.workout_one
        "workouts" -> R.string.workout_many
        "value" -> R.string.value_one
        "values" -> R.string.value_many
        "record" -> R.string.record_one
        "records" -> R.string.record_many
        "entry" -> R.string.entry_one
        "entries" -> R.string.entry_many
        "list" -> R.string.list_one
        "lists" -> R.string.list_many
        "rep" -> R.string.rep_one
        "reps" -> R.string.rep_many
        "today" -> R.string.today_lower
        "W" -> R.string.warmup_short
        "L" -> R.string.left_short
        "R" -> R.string.right_short
        "Language settings" -> R.string.language_settings
        "I agree to the Terms of Service and Privacy Policy" -> R.string.terms_intro
        "Clear search" -> R.string.common_clear_search
        "Weight" -> R.string.text_weight
        "Body" -> R.string.text_body
        "Bodyweight" -> R.string.text_bodyweight
        "Supporter" -> R.string.text_supporter
        "Pro for life" -> R.string.text_pro_for_life
        "Warm-up" -> R.string.text_warm_up
        "Back" -> R.string.muscle_back
        "3 days" -> R.string.program_three_days
        "4 days" -> R.string.program_four_days
        "5 days" -> R.string.program_five_days
        "3 or 6 days" -> R.string.program_three_six_days
        "left" -> R.string.catalog_left
        "right" -> R.string.catalog_right
        "Contributor" -> R.string.badge_contributor_title
        "Get a community exercise approved" -> R.string.badge_contributor_desc
        else -> exerciseNameResource(value)
    }

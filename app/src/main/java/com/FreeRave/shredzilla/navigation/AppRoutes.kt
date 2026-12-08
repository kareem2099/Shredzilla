package com.FreeRave.shredzilla.navigation

object AppRoutes {
    const val SUPPLEMENTS = "supplements"
    const val SPLASH = "splash"
    const val AUTH = "auth_flow"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val FORGOT_PASSWORD = "forgot_password"
    const val ONBOARDING = "onboarding_flow"
    const val GENDER_SELECTION = "gender_selection"
    const val PHYSICAL_DETAILS = "physical_details"
    const val REST_TIME_SELECTION = "rest_time_selection"
    const val WEEKLY_GOAL_SELECTION = "weekly_goal_selection"
    const val SETS = "sets" // Main screen for Workout tab (keeps "sets" route for deep-link compatibility)
    const val PROGRESS = "progress" // Progress tab: strength chart, stats, history, records, body, badges
    const val EXERCISE_LIST_SCREEN = "exercise_list_screen"
    const val SETTINGS = "settings_screen"
    const val ACCOUNT_SETTINGS = "account_settings_screen"
    const val UPDATE_USERNAME = "update_username_screen" 
    const val UNIT_SETTINGS = "unit_settings_screen" 
    const val WORKOUT_REMINDERS = "workout_reminders_screen" 
    const val DEFAULT_REST_TIME_SETTINGS = "default_rest_time_settings_screen" 
    const val THEME_SETTINGS = "theme_settings_screen" 
    const val ABOUT_YOU_SETTINGS = "about_you_settings" // Gender, age, height, weight from onboarding
    const val WEEKLY_GOAL_SETTINGS = "weekly_goal_settings" // Days per week from onboarding
    const val HELP_FEEDBACK = "help_feedback" // Support, feedback, FAQ, legal & diagnostics
    const val CREATE_NEW_LIST = "create_new_list_screen" 
    const val EXERCISE_LIST_DETAIL = "exercise_list_detail_screen/{listId}/{listName}" 
    const val EDIT_LIST_SCREEN = "edit_list_screen/{listId}" // New route for editing a list
    const val FITNESS_MAIN = "fitness_main" // Root for the main app content after auth/onboarding
    const val PRO = "pro" // Pro for life, ad hours and tips
    const val STATS = "stats" // Pro: advanced training stats
    const val SUPPORT = "support" // Tips for the developer
    const val BADGES = "badges" // Free badges and events
    const val PROGRAMS = "programs" // Ready-made splits
    const val WORKOUT = "workout/{listId}" // Guided session through one list
    const val WORKOUT_HISTORY = "workout_history"
    const val WORKOUT_LOG = "workout_log/{logId}"
    const val PERSONAL_RECORDS = "personal_records"
    const val BODY_MEASUREMENTS = "body_measurements"
    const val MEASUREMENT_ENTRY = "measurement_entry/{measurementId}" // "new" for a new entry
    const val EXERCISE_DETAIL = "exercise_detail/{exerciseId}" // New route for individual exercise details
}

package com.instabot.app.data.model

enum class GoalType {
    REELS_COUNT,
    WHOLE_APP_TIME
}

enum class DayStatus {
    ACTIVE,
    COMPLETED_SUCCESS,
    OVERRIDDEN,
    LIMIT_EXCEEDED,
    UNVERIFIED
}

enum class InstagramSurface {
    REELS_VIEWER,
    FEED,
    STORIES,
    DIRECT_MESSAGES,
    PROFILE,
    EXPLORE_GRID,
    COMMENTS_SHEET,
    UNKNOWN
}

package io.github.lqsymichaelluo.hexeditor

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

sealed class Screen(
    val route: String,
    @StringRes val title: Int,
    @DrawableRes val icon: Int
) {
    object Home: Screen(
        route = "home_screen",
        title = R.string.home,
        icon = R.drawable.ic_home_filled
    )
    object Settings: Screen(
        route = "settings_screen",
        title = R.string.settings,
        icon = R.drawable.ic_settings_filled
    )
}
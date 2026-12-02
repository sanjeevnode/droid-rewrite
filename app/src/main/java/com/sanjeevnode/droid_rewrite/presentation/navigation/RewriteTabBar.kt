package com.sanjeevnode.droid_rewrite.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteNavItem
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteNavigationBar

/** The bottom bar with the three tabs of [Routes.tabs]; [onSelect] receives the tapped tab's route. */
@Composable
fun RewriteTabBar(currentRoute: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val items = listOf(
        RewriteNavItem(stringResource(R.string.main_tab_home), R.drawable.ic_home, R.drawable.ic_home_filled),
        RewriteNavItem(stringResource(R.string.main_tab_personalities), R.drawable.ic_theater_comedy, R.drawable.ic_theater_comedy_filled),
        RewriteNavItem(stringResource(R.string.main_tab_settings), R.drawable.ic_settings, R.drawable.ic_settings_filled),
    )
    RewriteNavigationBar(
        items = items,
        selectedIndex = NavigationRules.tabIndex(currentRoute),
        onSelect = { index -> onSelect(Routes.tabs[index]) },
        modifier = modifier,
    )
}

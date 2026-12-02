@file:OptIn(ExperimentalMaterial3Api::class)

package com.buchmory.app.ui.insights

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.buchmory.app.ui.calendar.CalendarContent
import com.buchmory.app.ui.stats.StatsContent

/** Statistics and the reading calendar, as two Material tabs. */
@Composable
fun InsightsScreen(onBookClick: (Long) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            Column {
                TopAppBar(title = { Text("Insights") })
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        text = { Text("Statistics") },
                        icon = { Icon(Icons.Outlined.BarChart, contentDescription = null) },
                    )
                    Tab(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        text = { Text("Calendar") },
                        icon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null) },
                    )
                }
            }
        },
    ) { padding ->
        when (tab) {
            0 -> StatsContent(onBookClick, Modifier.padding(padding))
            else -> CalendarContent(onBookClick, Modifier.padding(padding))
        }
    }
}

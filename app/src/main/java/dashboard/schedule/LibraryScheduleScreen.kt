package com.example.stismartlib.ui.dashboard.schedule

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsPullRefresh

/** The web's Library schedule page; the dashboard shell's 30 s poll keeps it live. */
@Composable
fun LibraryScheduleScreen() {
    val repository = rememberLibraryRepository()
    var refreshError by remember { mutableStateOf<String?>(null) }
    ElmsPullRefresh(
        onRefresh = { repository.loadLibrarySchedule() },
        onRefreshError = { refreshError = it },
    ) {
        LazyColumn(contentPadding = PaddingValues(16.dp)) {
            refreshError?.let { item { ElmsBanner(message = it) } }
            item { LibrarySchedulePageContent(repository.librarySchedule) }
        }
    }
}

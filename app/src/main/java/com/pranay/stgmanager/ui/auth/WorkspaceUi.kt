package com.pranay.stgmanager.ui.auth

import android.app.Application
import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pranay.stgmanager.data.workspace.Workspace
import com.pranay.stgmanager.viewmodel.TaskViewModel

val LocalWorkspace = compositionLocalOf<Context?> { null }

@Composable
fun workspaceContext(): Context {
    val raw = LocalContext.current
    return LocalWorkspace.current ?: remember(raw) { Workspace.scoped(raw, Workspace.GUEST) }
}

@Composable
fun workspaceTaskViewModel(): TaskViewModel {
    val workspace = workspaceContext()
    val app = Workspace.base(workspace) as Application
    val factory = remember(workspace) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass == TaskViewModel::class.java)
                return TaskViewModel(app, workspace) as T
            }
        }
    }
    return viewModel(key = "tasks_${Workspace.token(workspace)}", factory = factory)
}

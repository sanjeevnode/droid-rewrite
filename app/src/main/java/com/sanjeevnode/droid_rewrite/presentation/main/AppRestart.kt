package com.sanjeevnode.droid_rewrite.presentation.main

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Process

/**
 * Starts the app afresh after "Reset app data": a new process that opens [MainActivity] in a new task, where the
 * empty stores send the user to onboarding.
 *
 * It asks Android to start [MainActivity] with NEW_TASK and CLEAR_TASK ([Intent.makeRestartActivityTask]), then
 * kills this process. `startActivity` returns once the system has recorded the launch, so when the process dies
 * the system starts a new one for that activity. A new process is the simplest correct way: DataStore allows one
 * active instance per file in a process, the open stores have the deleted files and key cached, and every ViewModel
 * holds repositories built on them. Rebuilding all of that in place would mean closing every store's scope and
 * recreating every activity, with no gain for a screen the user sees once. No helper library or extra restart
 * activity is needed.
 */
internal fun Context.restartApp() {
    startActivity(restartIntent(this))
    Process.killProcess(Process.myPid())
}

/** Opens [MainActivity] as the root of a new task, clearing the app's existing task. */
internal fun restartIntent(context: Context): Intent =
    Intent.makeRestartActivityTask(ComponentName(context, MainActivity::class.java))

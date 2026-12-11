package com.fahadali.oneos.session

import android.content.Context
import com.fahadali.oneos.AppText
import com.fahadali.oneos.R
import com.fahadali.oneos.core.root.RootScript

/**
 * Installs/removes the root-manager boot module for Sticky Mode. The module
 * checks that the preceding boot reached guest Home before attempting another
 * guest start; an unsuccessful boot disables itself so the next reboot is
 * One UI. The root script owns the module and the stage marker.
 */
object StickyJob : BackgroundJob<StickyJob.State>(State(), "aethersw-sticky") {
    data class State(
        val busy: Boolean = false,
        val enabled: Boolean = false,
        val message: String? = null,
    )

    fun refresh(ctx: Context) {
        if (state.busy) return
        val app = ctx.applicationContext
        update(state.copy(busy = true, message = null))
        executor.execute {
            val result = runCatching {
                RootVerbs.run(app, RootScript.Verb.STICKY, listOf("status"), silenceMs = 60_000L)
            }
            val reply = result.getOrNull()
            val enabled = reply?.reply?.results?.any { it == "sticky on" } == true
            val message = when {
                reply?.ok == true -> null
                else -> reply?.problem ?: result.exceptionOrNull()?.message
            }
            if (reply?.ok == true) SessionPrefs.setSticky(app, enabled)
            update(State(busy = false, enabled = if (reply?.ok == true) enabled else SessionPrefs.sticky(app), message = message))
        }
    }

    fun set(ctx: Context, enabled: Boolean) {
        if (state.busy) return
        val app = ctx.applicationContext
        update(state.copy(busy = true, message = null))
        executor.execute {
            val result = runCatching {
                RootVerbs.run(app, RootScript.Verb.STICKY, listOf(if (enabled) "on" else "off"), silenceMs = 60_000L)
            }
            val reply = result.getOrNull()
            val ok = reply?.ok == true
            if (ok) SessionPrefs.setSticky(app, enabled)
            val message = when {
                ok -> null
                reply?.problem != null -> reply.problem
                else -> result.exceptionOrNull()?.message ?: AppText.get(R.string.job_no_answer_from_root)
            }
            update(State(busy = false, enabled = if (ok) enabled else SessionPrefs.sticky(app), message = message))
        }
    }
}

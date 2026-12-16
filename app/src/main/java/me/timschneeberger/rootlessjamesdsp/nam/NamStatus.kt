package me.timschneeberger.rootlessjamesdsp.nam

import android.content.Context
import android.content.Intent
import me.timschneeberger.rootlessjamesdsp.utils.Constants
import me.timschneeberger.rootlessjamesdsp.utils.extensions.ContextExtensions.sendLocalBroadcast

object NamStatus {
    sealed class State {
        object Off : State()
        object Loading : State()
        data class Running(val sampleRate: Double, val channels: Int) : State()
        data class Failed(val reason: Reason, val detail: String? = null) : State()
    }

    enum class Reason {
        MissingFile,
        InvalidModel,
        LoadFailed,
        RateMismatch,
        UnsupportedLayout,
        Stopped,
        NotInThisBuild,
    }

    @Volatile
    var state: State = State.Off
        private set

    fun update(context: Context, newState: State) {
        if (state == newState) return
        state = newState
        context.sendLocalBroadcast(Intent(Constants.ACTION_NAM_STATUS_CHANGED))
    }
}

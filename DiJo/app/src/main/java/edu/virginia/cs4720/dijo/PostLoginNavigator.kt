package edu.virginia.cs4720.dijo.login

import android.app.Activity
import android.content.Intent
import edu.virginia.cs4720.dijo.MainActivity

fun interface PostLoginNavigator {
    fun openHome(activity: Activity)
}

object DefaultPostLoginNavigator : PostLoginNavigator {
    override fun openHome(activity: Activity) {
        val intent = Intent(activity, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        activity.startActivity(intent)
        activity.finish()
    }
}

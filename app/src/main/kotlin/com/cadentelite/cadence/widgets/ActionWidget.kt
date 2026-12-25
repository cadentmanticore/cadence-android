package com.cadentelite.cadence.widgets

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.RemoteViews
import com.cadentelite.cadence.CadenceApp
import com.cadentelite.cadence.R
import com.cadentelite.cadence.command.Actions

/** A one-cell widget bound to any [Actions] entry: one function per placed widget. */
class ActionWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = ids.forEach { render(context, manager, it) }

    override fun onDeleted(context: Context, ids: IntArray) {
        prefs(context).edit().apply { ids.forEach { remove("a$it") } }.apply()
    }

    companion object {
        /** Actions that make sense on a home screen. */
        fun variants() = Actions.all.filter { it.id != "none" && it.id != "back" && it.id != "share" }

        private fun prefs(context: Context) = context.getSharedPreferences("action_widgets", Context.MODE_PRIVATE)

        fun bind(context: Context, id: Int, action: String) {
            prefs(context).edit().putString("a$id", action).apply()
            render(context, AppWidgetManager.getInstance(context), id)
        }

        fun render(context: Context, manager: AppWidgetManager, id: Int) {
            val action = Actions.get(prefs(context).getString("a$id", null) ?: "play_pause")
            val views = RemoteViews(context.packageName, R.layout.w_action)
            views.setTextViewText(R.id.w_action_label, action.label)
            views.setImageViewResource(R.id.w_action_icon, icon(action.id))
            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val click = if (action.route != null) {
                PendingIntent.getActivity(context, id, Actions.openIntent(context, action.route), flags)
            } else {
                PendingIntent.getBroadcast(
                    context, id,
                    Intent(context, ActionWidgetReceiver::class.java).setData(Uri.parse("cadence-action://$id/${action.id}")), flags,
                )
            }
            views.setOnClickPendingIntent(R.id.w_action_root, click)
            manager.updateAppWidget(id, views)
        }

        private fun icon(id: String) = when {
            id.startsWith("play") -> R.drawable.ic_play
            id == "next" || id.startsWith("seek_fwd") -> R.drawable.ic_next
            id == "previous" || id == "restart" || id.startsWith("seek_back") -> R.drawable.ic_previous
            id.startsWith("shuffle") -> R.drawable.ic_shuffle
            id == "repeat" || id.startsWith("mode_") -> R.drawable.ic_repeat
            id == "favorite" -> R.drawable.ic_favorite
            id.startsWith("eq_") || id.endsWith("_toggle") -> R.drawable.ic_equalizer
            id.startsWith("sleep") -> R.drawable.ic_pause
            id == "open_search" -> R.drawable.ic_search
            else -> R.drawable.ic_stat_cadence
        }

        /** Asks the launcher to place a widget already bound to [action] (Android 8+). */
        fun requestPin(context: Context, action: String): Boolean {
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            prefs(context).edit().putString("pending", action).apply()
            val done = PendingIntent.getBroadcast(
                context, 7, Intent(context, ActionWidgetReceiver::class.java).setAction("pinned"),
                // The launcher must be able to add the new widget id to this intent.
                PendingIntent.FLAG_UPDATE_CURRENT or if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0,
            )
            return manager.requestPinAppWidget(ComponentName(context, ActionWidget::class.java), null, done)
        }

        fun takePending(context: Context): String? = prefs(context).getString("pending", null)
    }
}

class ActionWidgetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "pinned") {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
            val action = ActionWidget.takePending(context)
            if (id != 0 && action != null) ActionWidget.bind(context, id, action)
            return
        }
        val action = intent.data?.lastPathSegment ?: return
        val container = (context.applicationContext as CadenceApp).container
        val pending = goAsync()
        container.player.connect()
        Actions.run(action, context.applicationContext, container)
        // Gives the media controller time to connect and deliver the queued command.
        Handler(Looper.getMainLooper()).postDelayed({ pending.finish() }, 2500)
    }
}

class ActionWidgetConfigActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()
        val actions = ActionWidget.variants()
        val list = ListView(this)
        list.fitsSystemWindows = true
        list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, actions.map { "${it.group}  ·  ${it.label}" })
        list.setOnItemClickListener { _, _, position, _ ->
            ActionWidget.bind(this, id, actions[position].id)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
            finish()
        }
        setContentView(list)
    }
}

package com.cove.todo;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/** 4x2（可拖动缩放）待办小组件。点条目即切换完成状态。 */
public class TodoWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        for (int id : appWidgetIds) {
            manager.updateAppWidget(id, WidgetCore.build(context, id));
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager,
                                          int appWidgetId, Bundle newOptions) {
        manager.updateAppWidget(appWidgetId, WidgetCore.build(context, appWidgetId));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (WidgetCore.ACTION_TOGGLE.equals(action)) {
            long itemId = intent.getLongExtra(WidgetCore.EXTRA_ITEM_ID, -1L);
            if (itemId > 0) {
                TodoStore.get(context).toggle(itemId);
                WidgetCore.refreshAll(context);
            }
            return;
        }
        // 部分桌面在应用更新后不会主动重拉 RemoteViews，会停在空白 initialLayout 上
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            WidgetCore.refreshAll(context);
            WidgetCore.refreshSoon(context);
            return;
        }
        super.onReceive(context, intent);
    }
}

package com.cove.todo;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Paint;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

import java.util.List;

/**
 * 配色与小组件渲染。只有浅色 / 深色两套主题（默认浅色），
 * 由用户在 App 里选择，App 与组件共用同一份取值，手动选择会覆盖系统深色。
 */
final class WidgetCore {

    static final String ACTION_TOGGLE = "com.cove.todo.action.TOGGLE";
    static final String EXTRA_WIDGET_ID = "widget_id";
    static final String EXTRA_ITEM_ID = "item_id";

    /** 点卡片跳转 App 时携带的目标：标签页 / 笔记 / 象限。 */
    static final String EXTRA_TAB = "tab";
    static final String EXTRA_NOTE_ID = "note_id";
    static final String EXTRA_QUADRANT = "quadrant";
    static final String EXTRA_NEW_NOTE = "new_note";

    static final int TAB_TODO = 0;
    static final int TAB_QUADRANT = 1;
    static final int TAB_NOTES = 2;

    /** 4×2 待办组件：单列，一行一条，最多显示 4 条。 */
    private static final int ROWS = 4;
    private static final int[] ROW_IDS = {R.id.row_0, R.id.row_1, R.id.row_2, R.id.row_3};
    private static final int[] ROW_ICON = {
            R.id.row_icon_0, R.id.row_icon_1, R.id.row_icon_2, R.id.row_icon_3};
    private static final int[] ROW_TEXT = {
            R.id.row_text_0, R.id.row_text_1, R.id.row_text_2, R.id.row_text_3};
    private static final int[] ROW_DONE = {
            R.id.row_done_0, R.id.row_done_1, R.id.row_done_2, R.id.row_done_3};

    /** 笔记布局里的行数，与 widget_notes.xml 一致。 */
    private static final int NOTE_ROWS = 5;
    private static final int[] NOTE_TEXT = {
            R.id.note_0, R.id.note_1, R.id.note_2, R.id.note_3, R.id.note_4};

    /** 尺寸常量（dp），与 layout 里的 padding / 行高保持一致：整体按「特大」字号配。 */
    private static final int PADDING_V = 24;
    private static final int HEADER_H = 26;
    private static final int ROW_GAP = 4;
    private static final int ROW_H = 28;
    private static final int NOTE_ROW_H = 34;

    /** 四象限组件的高度预算（dp）：根 padding、标题行、区块间距与单元格内边距。 */
    private static final int Q_PADDING_V = 16;
    private static final int Q_HEADER_H = 26;
    private static final int Q_MARGIN_TOP = 4;
    private static final int Q_ROW_GAP = 8;
    private static final int Q_CELL_PADDING_V = 16;
    private static final int Q_LABEL_H = 21;
    private static final int Q_ITEM_H = 22;

    /** 一套配色：卡片/象限区块 drawable、勾选图标与全部文字/表面色。 */
    static final class Palette {
        final int cardRes;
        final int cellRes;
        final int checkIcon;
        final int ringIcon;
        final int page;
        final int surface;
        final int alt;
        final int title;
        final int item;
        final int done;
        final int secondary;
        final int ring;
        final int accent;
        final int onAccent;
        final boolean light;

        Palette(int cardRes, int cellRes, int checkIcon, int ringIcon,
                int page, int surface, int alt,
                int title, int item, int done, int secondary, int ring,
                int accent, int onAccent, boolean light) {
            this.cardRes = cardRes;
            this.cellRes = cellRes;
            this.checkIcon = checkIcon;
            this.ringIcon = ringIcon;
            this.page = page;
            this.surface = surface;
            this.alt = alt;
            this.title = title;
            this.item = item;
            this.done = done;
            this.secondary = secondary;
            this.ring = ring;
            this.accent = accent;
            this.onAccent = onAccent;
            this.light = light;
        }
    }

    private static final Palette LIGHT = new Palette(
            R.drawable.bg_card_light, R.drawable.bg_cell_light,
            R.drawable.ic_check_light, R.drawable.ic_ring_light,
            0xFFF4F4F6, 0xFFFFFFFF, 0xFFEFEFF2,
            0xFF16171A, 0xFF16171A, 0xFFB4B6BB, 0xFF8A8D93, 0xFFCDCFD4,
            0xFF4A6591, 0xFFFFFFFF, true);

    private static final Palette DARK = new Palette(
            R.drawable.bg_card_dark, R.drawable.bg_cell_dark,
            R.drawable.ic_check_dark, R.drawable.ic_ring_dark,
            0xFF101012, 0xFF191A1D, 0xFF222326,
            0xFFECEDEF, 0xFFECEDEF, 0xFF6B6E74, 0xFF9A9DA3, 0xFF46484E,
            0xFF9BB4D4, 0xFF121417, false);

    private WidgetCore() {
    }

    // ---------- 配色查询 ----------

    static Palette palette(Context context) {
        return TodoStore.get(context).theme() == TodoStore.THEME_DARK ? DARK : LIGHT;
    }

    /** App 用的配色（与组件同一份）。 */
    static Palette ui(Context context) {
        return palette(context);
    }

    /** 配色选项的色块：浅色用白，深色用深卡片色。 */
    static int swatch(Context context, int theme) {
        return theme == TodoStore.THEME_DARK ? DARK.surface : LIGHT.surface;
    }

    // ---------- 组件刷新 ----------

    static ComponentName[] providers(Context context) {
        return new ComponentName[]{
                new ComponentName(context, TodoWidgetProvider.class),
                new ComponentName(context, QuadrantWidgetProvider.class),
                new ComponentName(context, NotesWidgetProvider.class)};
    }

    /** 组件刷新走后台线程，避免拖动、保存等操作阻塞主线程。 */
    private static final java.util.concurrent.ExecutorService REFRESH =
            java.util.concurrent.Executors.newSingleThreadExecutor();

    /** 刷新所有已添加的小组件。 */
    static void refreshAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        for (ComponentName provider : providers(context)) {
            for (int id : manager.getAppWidgetIds(provider)) {
                manager.updateAppWidget(id, build(context, id));
            }
        }
    }

    /** 异步刷新组件：主线程只提交任务，实际 bind/RemoteViews 在后台完成。 */
    static void refreshAllAsync(final Context context) {
        final Context app = context.getApplicationContext();
        REFRESH.execute(new Runnable() {
            @Override
            public void run() {
                refreshAll(app);
            }
        });
    }

    /** 应用更新后桌面可能晚一步重建 RemoteViews，延迟再刷一次兜底。 */
    static void refreshSoon(Context context) {
        final Context app = context.getApplicationContext();
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                new Runnable() {
                    @Override
                    public void run() {
                        refreshAllAsync(app);
                    }
                }, 3000L);
    }

    static RemoteViews build(Context context, int widgetId) {
        // 组件内部的文案（标题、空态、象限名、+N）按 App 里选的语言取资源
        Context ctx = Lang.wrap(context);
        AppWidgetProviderInfo info = AppWidgetManager.getInstance(ctx).getAppWidgetInfo(widgetId);
        String cls = info == null || info.provider == null ? "" : info.provider.getClassName();
        if (cls.endsWith("QuadrantWidgetProvider")) {
            return buildQuadrant(ctx, widgetId);
        }
        if (cls.endsWith("NotesWidgetProvider")) {
            return buildNotes(ctx, widgetId);
        }
        return buildTodo(ctx, widgetId);
    }

    // ---------- 待办（4 列宽 × 2 行高） ----------

    private static RemoteViews buildTodo(Context context, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_todo);
        Palette palette = palette(context);

        // 与 App 列表同一顺序：未完成在上、已完成沉底
        List<TodoStore.Item> items = TodoStore.get(context).displayItems();
        int done = 0;
        for (TodoStore.Item it : items) {
            if (it.done) {
                done++;
            }
        }
        views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_title));
        views.setTextViewText(R.id.widget_add, context.getString(R.string.widget_add_symbol));
        views.setTextViewText(R.id.widget_empty, context.getString(R.string.widget_empty));
        views.setTextViewText(R.id.widget_count, items.isEmpty() ? "" : done + "/" + items.size());
        views.setViewVisibility(R.id.widget_items, items.isEmpty() ? View.GONE : View.VISIBLE);

        int visible = Math.min(items.size(), capacityFor(widgetHeightDp(context, widgetId)));
        for (int i = 0; i < ROWS; i++) {
            if (i < visible) {
                TodoStore.Item item = items.get(i);
                views.setViewVisibility(ROW_IDS[i], View.VISIBLE);
                views.setImageViewResource(ROW_ICON[i],
                        item.done ? palette.checkIcon : palette.ringIcon);
                views.setTextViewText(ROW_TEXT[i], item.done ? "" : item.title);
                views.setTextViewText(ROW_DONE[i], item.done ? item.title : "");
                views.setViewVisibility(ROW_TEXT[i], item.done ? View.GONE : View.VISIBLE);
                views.setViewVisibility(ROW_DONE[i], item.done ? View.VISIBLE : View.GONE);
                if (item.done) {
                    views.setInt(ROW_DONE[i], "setPaintFlags",
                            Paint.ANTI_ALIAS_FLAG | Paint.STRIKE_THRU_TEXT_FLAG);
                }
                views.setTextColor(ROW_TEXT[i], palette.item);
                views.setTextColor(ROW_DONE[i], palette.done);
                views.setOnClickPendingIntent(ROW_IDS[i], toggleIntent(context, widgetId, i, item.id));
            } else {
                views.setViewVisibility(ROW_IDS[i], View.GONE);
            }
        }
        views.setViewVisibility(R.id.widget_empty, items.isEmpty() ? View.VISIBLE : View.GONE);

        views.setInt(R.id.widget_root, "setBackgroundResource", palette.cardRes);
        views.setTextColor(R.id.widget_title, palette.title);
        views.setTextColor(R.id.widget_count, palette.secondary);
        views.setTextColor(R.id.widget_add, palette.secondary);
        views.setTextColor(R.id.widget_empty, palette.secondary);

        PendingIntent open = openIntent(context, 1000, TAB_TODO, -1L, 0);
        views.setOnClickPendingIntent(R.id.widget_header, open);
        views.setOnClickPendingIntent(R.id.widget_add, open);
        views.setOnClickPendingIntent(R.id.widget_empty, open);
        return views;
    }

    // ---------- 四象限 ----------

    private static final int[] Q_LABEL = {
            R.id.quad_label_1, R.id.quad_label_2, R.id.quad_label_3, R.id.quad_label_4};
    private static final int[] Q_COUNT = {
            R.id.quad_count_1, R.id.quad_count_2, R.id.quad_count_3, R.id.quad_count_4};
    private static final int[] Q_ITEM = {
            R.id.quad_item_1, R.id.quad_item_2, R.id.quad_item_3, R.id.quad_item_4};
    private static final int[] Q_ITEM_B = {
            R.id.quad_item_b_1, R.id.quad_item_b_2, R.id.quad_item_b_3, R.id.quad_item_b_4};
    private static final int[] Q_MORE = {
            R.id.quad_more_1, R.id.quad_more_2, R.id.quad_more_3, R.id.quad_more_4};
    private static final int[] Q_ROW_B = {
            R.id.quad_row_b_1, R.id.quad_row_b_2, R.id.quad_row_b_3, R.id.quad_row_b_4};
    private static final int[] Q_CELL = {
            R.id.quad_cell_1, R.id.quad_cell_2, R.id.quad_cell_3, R.id.quad_cell_4};

    /** 每个象限区块最多显示两条，其余用「+N」提示。 */
    private static final int Q_VISIBLE = 2;

    private static RemoteViews buildQuadrant(Context context, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_quadrant);
        Palette palette = palette(context);

        List<TodoStore.Item> items = TodoStore.get(context).displayItems();
        int capacity = quadCapacity(widgetHeightDp(context, widgetId));
        String dash = context.getString(R.string.empty_dash);
        int total = 0;
        views.setTextViewText(R.id.quad_title, context.getString(R.string.quad_title));
        for (int q = 1; q <= 4; q++) {
            java.util.List<String> titles = new java.util.ArrayList<>();
            for (TodoStore.Item it : items) {
                if (it.quadrant == q && !it.done) {
                    titles.add(it.title);
                }
            }
            total += titles.size();
            // 字号调大后按可用高度少显示几条，剩下的用「+N」提示，不缩字号
            int visible = Math.min(titles.size(), capacity);
            int rest = titles.size() - visible;
            boolean hasFirst = visible >= 1;
            boolean hasSecond = visible >= 2;

            views.setTextViewText(Q_LABEL[q - 1], context.getString(quadLabelRes(q)));
            views.setTextViewText(Q_COUNT[q - 1], String.valueOf(titles.size()));
            views.setTextViewText(Q_ITEM[q - 1],
                    hasFirst ? titles.get(0) : titles.isEmpty() ? dash : "");
            views.setViewVisibility(Q_ITEM[q - 1],
                    hasFirst || titles.isEmpty() ? View.VISIBLE : View.GONE);
            views.setTextViewText(Q_ITEM_B[q - 1], hasSecond ? titles.get(1) : "");
            views.setTextViewText(Q_MORE[q - 1],
                    rest > 0 ? context.getString(R.string.widget_more, rest) : "");
            views.setViewVisibility(Q_ROW_B[q - 1],
                    hasSecond || rest > 0 ? View.VISIBLE : View.GONE);
            views.setOnClickPendingIntent(Q_CELL[q - 1],
                    openIntent(context, 1100 + q, TAB_QUADRANT, -1L, q));
        }
        views.setTextViewText(R.id.quad_total, total == 0
                ? "" : context.getResources().getQuantityString(
                        R.plurals.widget_quad_total, total, total));

        views.setInt(R.id.quad_root, "setBackgroundResource", palette.cardRes);
        views.setTextColor(R.id.quad_title, palette.title);
        views.setTextColor(R.id.quad_total, palette.secondary);
        for (int i = 0; i < 4; i++) {
            views.setInt(Q_CELL[i], "setBackgroundResource", palette.cellRes);
            views.setTextColor(Q_LABEL[i], palette.secondary);
            views.setTextColor(Q_COUNT[i], palette.title);
            views.setTextColor(Q_ITEM[i], palette.item);
            views.setTextColor(Q_ITEM_B[i], palette.item);
            views.setTextColor(Q_MORE[i], palette.secondary);
        }
        views.setOnClickPendingIntent(R.id.quad_header,
                openIntent(context, 1100, TAB_QUADRANT, -1L, 0));
        return views;
    }

    // ---------- 笔记 ----------

    private static RemoteViews buildNotes(Context context, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_notes);
        Palette palette = palette(context);

        List<TodoStore.Note> notes = TodoStore.get(context).notes();
        views.setTextViewText(R.id.notes_title, context.getString(R.string.notes_title));
        views.setTextViewText(R.id.notes_add, context.getString(R.string.widget_add_symbol));
        views.setTextViewText(R.id.notes_empty, context.getString(R.string.notes_empty));
        views.setTextViewText(R.id.notes_count, notes.isEmpty()
                ? "" : context.getResources().getQuantityString(
                        R.plurals.widget_notes_count, notes.size(), notes.size()));

        int visible = Math.min(notes.size(),
                capacityFor(widgetHeightDp(context, widgetId), NOTE_ROW_H));
        if (visible > NOTE_ROWS) {
            visible = NOTE_ROWS;
        }
        for (int i = 0; i < NOTE_ROWS; i++) {
            if (i < visible) {
                views.setViewVisibility(NOTE_TEXT[i], View.VISIBLE);
                views.setTextViewText(NOTE_TEXT[i], notes.get(i).text);
            } else {
                views.setViewVisibility(NOTE_TEXT[i], View.GONE);
            }
        }
        views.setViewVisibility(R.id.notes_items, notes.isEmpty() ? View.GONE : View.VISIBLE);
        views.setViewVisibility(R.id.notes_empty, notes.isEmpty() ? View.VISIBLE : View.GONE);

        views.setInt(R.id.notes_root, "setBackgroundResource", palette.cardRes);
        views.setTextColor(R.id.notes_title, palette.title);
        views.setTextColor(R.id.notes_count, palette.secondary);
        views.setTextColor(R.id.notes_add, palette.secondary);
        views.setTextColor(R.id.notes_empty, palette.secondary);
        for (int i = 0; i < NOTE_ROWS; i++) {
            views.setTextColor(NOTE_TEXT[i], palette.item);
        }

        PendingIntent open = openIntent(context, 1200, TAB_NOTES, -1L, 0, false);
        views.setOnClickPendingIntent(R.id.notes_header, open);
        views.setOnClickPendingIntent(R.id.notes_add,
                openIntent(context, 1201, TAB_NOTES, -1L, 0, true));
        views.setOnClickPendingIntent(R.id.notes_empty,
                openIntent(context, 1202, TAB_NOTES, -1L, 0, true));
        // 每条笔记各自的 requestCode：点哪条就进哪条的整页编辑
        for (int i = 0; i < NOTE_ROWS; i++) {
            long noteId = i < visible ? notes.get(i).id : -1L;
            views.setOnClickPendingIntent(NOTE_TEXT[i],
                    openIntent(context, 1210 + i, TAB_NOTES, noteId, 0, false));
        }
        return views;
    }

    // ---------- 公共 ----------

    /** 读取桌面给出的实际高度（dp）。 */
    private static int widgetHeightDp(Context context, int widgetId) {
        Bundle options = AppWidgetManager.getInstance(context).getAppWidgetOptions(widgetId);
        int height = 0;
        if (options != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                height = (int) sizesHeight(context, options);
            }
            if (height <= 0) {
                int max = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
                int min = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
                height = Math.max(max, min);
            }
        }
        return height > 0 ? height : 110;
    }

    /**
     * OPTION_APPWIDGET_SIZES 会同时给出竖屏与横屏两种尺寸，
     * 按当前屏幕方向取：竖屏取最高的那个，横屏取最矮的那个。
     */
    @android.annotation.TargetApi(Build.VERSION_CODES.S)
    private static float sizesHeight(Context context, Bundle options) {
        List<android.util.SizeF> sizes = options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
        if (sizes == null || sizes.isEmpty()) {
            return 0f;
        }
        boolean landscape = context.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        float height = landscape ? Float.MAX_VALUE : 0f;
        for (android.util.SizeF size : sizes) {
            height = landscape
                    ? Math.min(height, size.getHeight())
                    : Math.max(height, size.getHeight());
        }
        return height;
    }

    /** 待办组件单列显示：按高度算能放几条，最多 4 条。 */
    private static int capacityFor(int heightDp) {
        int lines = (heightDp - PADDING_V - HEADER_H - ROW_GAP) / ROW_H;
        if (lines < 1) {
            lines = 1;
        }
        if (lines > ROWS) {
            lines = ROWS;
        }
        return lines;
    }

    /** 四象限：按高度算每个区块能放几条（0~2），放不下的用「+N」提示。 */
    private static int quadCapacity(int heightDp) {
        int cellH = (heightDp - Q_PADDING_V - Q_HEADER_H - Q_MARGIN_TOP - Q_ROW_GAP) / 2;
        int room = cellH - Q_CELL_PADDING_V - Q_LABEL_H;
        int capacity = room / Q_ITEM_H;
        if (capacity < 0) {
            capacity = 0;
        }
        return Math.min(capacity, Q_VISIBLE);
    }

    private static int quadLabelRes(int quadrant) {
        switch (quadrant) {
            case 1:
                return R.string.quad_1;
            case 2:
                return R.string.quad_2;
            case 3:
                return R.string.quad_3;
            default:
                return R.string.quad_4;
        }
    }

    private static int capacityFor(int heightDp, int rowH) {
        int usable = heightDp - PADDING_V - HEADER_H - ROW_GAP;
        int capacity = usable / rowH;
        if (capacity < 1) {
            capacity = 1;
        }
        return Math.min(capacity, NOTE_ROWS);
    }

    private static PendingIntent toggleIntent(Context context, int widgetId, int row, long itemId) {
        Intent intent = new Intent(context, TodoWidgetProvider.class);
        intent.setAction(ACTION_TOGGLE);
        intent.putExtra(EXTRA_WIDGET_ID, widgetId);
        intent.putExtra(EXTRA_ITEM_ID, itemId);
        return PendingIntent.getBroadcast(context, widgetId * 100 + row, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent openIntent(Context context, int requestCode,
                                           int tab, long noteId, int quadrant) {
        return openIntent(context, requestCode, tab, noteId, quadrant, false);
    }

    /**
     * 点卡片的跳转：每个目标用各自的 requestCode，extra 用 FLAG_UPDATE_CURRENT 覆盖，
     * 多个组件实例同时存在时 extra 不会串到别的卡片上。
     */
    private static PendingIntent openIntent(Context context, int requestCode,
                                           int tab, long noteId, int quadrant,
                                           boolean newNote) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra(EXTRA_TAB, tab);
        if (noteId > 0) {
            intent.putExtra(EXTRA_NOTE_ID, noteId);
        }
        if (quadrant > 0) {
            intent.putExtra(EXTRA_QUADRANT, quadrant);
        }
        if (newNote) {
            intent.putExtra(EXTRA_NEW_NOTE, true);
        }
        return PendingIntent.getActivity(context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}

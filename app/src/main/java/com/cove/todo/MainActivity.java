package com.cove.todo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * 主界面：待办（可拖动排序）/ 四象限 / 笔记。
 * 每个标签页底部都有显眼的添加入口；点条目进入编辑，编辑框里可删除。
 */
public class MainActivity extends Activity {

    private static final int TAB_TODO = WidgetCore.TAB_TODO;
    private static final int TAB_QUADRANT = WidgetCore.TAB_QUADRANT;
    private static final int TAB_NOTES = WidgetCore.TAB_NOTES;

    private static final int[] THEME_NAMES = {R.string.theme_light, R.string.theme_dark};

    private TodoStore store;
    private WidgetCore.Palette p;
    private int tab = TAB_TODO;
    /** 从组件点进来时要高亮的象限（1~4，0 表示不高亮）。 */
    private int highlightQuadrant;
    /** 正在进行中的拖动（切到后台时用来复位，避免回来停在中途状态）。 */
    private DragTouchListener activeDrag;

    private View root;
    private LinearLayout list;
    private LinearLayout notesList;
    private LinearLayout quadGrid;
    private LinearLayout themes;
    private ScrollView pageTodo;
    private ScrollView pageQuadrant;
    private ScrollView pageNotes;
    private LinearLayout tabs;
    private TextView title;
    private TextView tabTodo;
    private TextView tabQuadrant;
    private TextView tabNotes;
    private TextView summary;
    private TextView emptyTodo;
    private TextView emptyNotes;
    private TextView addButton;
    private TextView tip;
    private TextView langButton;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = TodoStore.get(this);
        p = WidgetCore.ui(this);
        // 让系统对话框（编辑框、菜单）跟随所选主题
        setTheme(p.light ? android.R.style.Theme_DeviceDefault_Light_NoActionBar
                : android.R.style.Theme_DeviceDefault_NoActionBar);
        setContentView(R.layout.activity_main);

        root = findViewById(R.id.root);
        list = findViewById(R.id.list);
        notesList = findViewById(R.id.notes_list);
        quadGrid = findViewById(R.id.quad_grid);
        themes = findViewById(R.id.themes);
        tabs = findViewById(R.id.tabs);
        pageTodo = findViewById(R.id.page_todo);
        pageQuadrant = findViewById(R.id.page_quadrant);
        pageNotes = findViewById(R.id.page_notes);
        title = findViewById(R.id.title);
        tabTodo = findViewById(R.id.tab_todo);
        tabQuadrant = findViewById(R.id.tab_quadrant);
        tabNotes = findViewById(R.id.tab_notes);
        summary = findViewById(R.id.summary);
        emptyTodo = findViewById(R.id.empty_todo);
        emptyNotes = findViewById(R.id.empty_notes);
        addButton = findViewById(R.id.add_button);
        tip = findViewById(R.id.tip);
        langButton = findViewById(R.id.lang_button);

        tabTodo.setOnClickListener(v -> setTab(TAB_TODO));
        tabQuadrant.setOnClickListener(v -> setTab(TAB_QUADRANT));
        tabNotes.setOnClickListener(v -> setTab(TAB_NOTES));
        addButton.setOnClickListener(v -> onAdd());
        langButton.setOnClickListener(v -> chooseLanguage());

        applyTheme();
        setTab(TAB_TODO);
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    /** 组件点卡片进来：切到对应标签页，必要时直接打开某条笔记、定位到某个象限。 */
    private void handleIntent(Intent intent) {
        if (intent == null) {
            return;
        }
        int targetTab = intent.getIntExtra(WidgetCore.EXTRA_TAB, -1);
        long noteId = intent.getLongExtra(WidgetCore.EXTRA_NOTE_ID, -1L);
        int quadrant = intent.getIntExtra(WidgetCore.EXTRA_QUADRANT, 0);
        boolean newNote = intent.getBooleanExtra(WidgetCore.EXTRA_NEW_NOTE, false);
        if (targetTab == TAB_TODO || targetTab == TAB_QUADRANT || targetTab == TAB_NOTES) {
            setTab(targetTab);
        }
        if (quadrant > 0) {
            focusQuadrant(quadrant);
        }
        if (noteId > 0) {
            openNoteEditor(noteId);
        } else if (newNote) {
            openNoteEditor(-1);
        }
        // 组件可能在桌面改过数据（勾选完成），页面已经在最前时不会走 onResume，这里补一次渲染
        render();
    }

    /** 定位到某个象限：滚动到对应行并短暂高亮。 */
    private void focusQuadrant(final int quadrant) {
        highlightQuadrant = quadrant;
        renderQuadrant();
        pageQuadrant.post(new Runnable() {
            @Override
            public void run() {
                View line = quadGrid.getChildAt((quadrant - 1) / 2);
                if (line != null) {
                    pageQuadrant.smoothScrollTo(0, Math.max(0, line.getTop() - dp(10)));
                }
            }
        });
        pageQuadrant.postDelayed(new Runnable() {
            @Override
            public void run() {
                highlightQuadrant = 0;
                if (tab == TAB_QUADRANT) {
                    renderQuadrant();
                }
            }
        }, 1600L);
    }

    @Override
    protected void onResume() {
        super.onResume();
        p = WidgetCore.ui(this);
        applyTheme();
        // 打开 App 时同步一次小组件（部分桌面在进程被清理/应用更新后不会主动刷新）
        WidgetCore.refreshAllAsync(this);
    }

    /**
     * 拖动中被切走（回桌面、来电、锁屏）时系统不会补发 UP，这里主动复位视图，
     * 否则回到前台会看到列表停在“让位”错位状态。不落盘，顺序保持不变。
     */
    @Override
    protected void onPause() {
        super.onPause();
        if (activeDrag != null) {
            activeDrag.abort();
            activeDrag = null;
        }
    }

    // ---------- 主题 ----------

    /** 整套界面（标题、标签、列表、按钮、色块、卡片）跟随所选配色。 */
    private void applyTheme() {
        root.setBackgroundColor(p.page);
        applySystemBars();

        title.setTextColor(p.title);
        summary.setTextColor(p.secondary);
        emptyTodo.setTextColor(p.secondary);
        emptyNotes.setTextColor(p.secondary);
        tip.setTextColor(p.secondary);
        langButton.setTextColor(p.secondary);

        tabs.setBackground(rounded(p.alt, 18));
        addButton.setBackground(rounded(p.accent, 23));
        addButton.setTextColor(p.onAccent);

        buildThemeSwatches();
        styleTabs();
        updateAddLabel();
        render();
    }

    private void applySystemBars() {
        Window window = getWindow();
        window.setStatusBarColor(p.page);
        window.setNavigationBarColor(p.page);
        int flags = window.getDecorView().getSystemUiVisibility();
        if (p.light) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        } else {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        window.getDecorView().setSystemUiVisibility(flags);
    }

    /** 只有两个选项：浅色 / 深色，默认浅色。 */
    private void buildThemeSwatches() {
        themes.removeAllViews();
        int current = store.theme();
        for (int i = 0; i < THEME_NAMES.length; i++) {
            final int themeId = i;
            View swatch = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(20), dp(20));
            lp.leftMargin = dp(10);
            swatch.setLayoutParams(lp);

            GradientDrawable fill = new GradientDrawable();
            fill.setShape(GradientDrawable.OVAL);
            fill.setColor(WidgetCore.swatch(this, i));
            fill.setStroke(dp(1), p.ring);

            if (i == current) {
                GradientDrawable ring = new GradientDrawable();
                ring.setShape(GradientDrawable.OVAL);
                ring.setColor(android.graphics.Color.TRANSPARENT);
                ring.setStroke(dp(1.5f), p.accent);
                android.graphics.drawable.LayerDrawable layers =
                        new android.graphics.drawable.LayerDrawable(
                                new android.graphics.drawable.Drawable[]{ring, fill});
                layers.setLayerInset(1, dp(4), dp(4), dp(4), dp(4));
                swatch.setBackground(layers);
            } else {
                swatch.setBackground(fill);
            }
            swatch.setContentDescription(getString(THEME_NAMES[i]));
            swatch.setOnClickListener(v -> {
                store.setTheme(themeId);
                recreate();
            });
            themes.addView(swatch);
        }
    }

    // ---------- 语言 ----------

    /** 跟随系统 / 中文 / English：改完立即重建界面，并让组件文案跟着换。 */
    private void chooseLanguage() {
        final int[] values = {TodoStore.LANG_SYSTEM, TodoStore.LANG_ZH, TodoStore.LANG_EN};
        final String[] labels = {
                getString(R.string.language_system), getString(R.string.language_zh),
                getString(R.string.language_en)};
        int current = store.language();
        int checked = current == TodoStore.LANG_ZH ? 1 : current == TodoStore.LANG_EN ? 2 : 0;
        new AlertDialog.Builder(this)
                .setTitle(R.string.language_label)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (values[which] == store.language()) {
                        return;
                    }
                    store.setLanguage(values[which]);
                    WidgetCore.refreshAllAsync(MainActivity.this);
                    recreate();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // ---------- 标签页 ----------

    private void setTab(int which) {
        tab = which;
        pageTodo.setVisibility(which == TAB_TODO ? View.VISIBLE : View.GONE);
        pageQuadrant.setVisibility(which == TAB_QUADRANT ? View.VISIBLE : View.GONE);
        pageNotes.setVisibility(which == TAB_NOTES ? View.VISIBLE : View.GONE);
        styleTabs();
        updateAddLabel();
        render();
    }

    private void updateAddLabel() {
        addButton.setText(tab == TAB_NOTES ? R.string.add_note
                : tab == TAB_QUADRANT ? R.string.add_quadrant : R.string.add_todo);
    }

    private void styleTabs() {
        styleTab(tabTodo, tab == TAB_TODO);
        styleTab(tabQuadrant, tab == TAB_QUADRANT);
        styleTab(tabNotes, tab == TAB_NOTES);
    }

    private void styleTab(TextView view, boolean selected) {
        view.setTextColor(selected ? p.title : p.secondary);
        view.setBackground(selected ? rounded(tabSelected(), 12) : null);
        view.setTypeface(Typeface.create(
                selected ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
    }

    /** 选中标签的底色：浅色用白卡片叠一点主色，深色提亮并掺入主色。 */
    private int tabSelected() {
        return mix(p.alt, p.accent, p.light ? 0.14f : 0.22f);
    }

    // ---------- 添加 / 编辑 ----------

    private void onAdd() {
        if (tab == TAB_NOTES) {
            openNoteEditor(-1);
        } else if (tab == TAB_QUADRANT) {
            chooseQuadrant();
        } else {
            showTodoDialog(null, TodoStore.Q_NONE);
        }
    }

    /** 笔记走整页编辑，不用小对话框。 */
    private void openNoteEditor(long noteId) {
        startActivity(new Intent(this, NoteEditorActivity.class)
                .putExtra(NoteEditorActivity.EXTRA_NOTE_ID, noteId));
    }

    /** 四象限页的添加入口：先选象限，再输入内容。 */
    private void chooseQuadrant() {
        final String[] options = {
                getString(R.string.quad_1), getString(R.string.quad_2),
                getString(R.string.quad_3), getString(R.string.quad_4)};
        new AlertDialog.Builder(this)
                .setTitle(R.string.choose_quadrant)
                .setItems(options, (dialog, which) -> showTodoDialog(null, which + 1))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showTodoDialog(final TodoStore.Item item, final int quadrant) {
        final EditText input = dialogInput(item == null ? null : item.title,
                getString(R.string.hint_todo));
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(item == null ? R.string.dialog_todo_new : R.string.dialog_todo_edit)
                .setView(input)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String text = input.getText().toString().trim();
                    if (text.isEmpty()) {
                        return;
                    }
                    if (item == null) {
                        store.add(text, quadrant);
                    } else {
                        store.updateTitle(item.id, text);
                    }
                    afterChange();
                })
                .setNegativeButton(R.string.cancel, null);
        if (item != null) {
            builder.setNeutralButton(R.string.delete,
                    (d, w) -> confirmDelete(item));
        }
        builder.show();
    }

    private EditText dialogInput(String value, String hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setText(value == null ? "" : value);
        input.setSelection(input.getText().length());
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setSingleLine(true);
        input.setPadding(dp(20), dp(12), dp(20), dp(12));
        input.requestFocus();
        return input;
    }

    private void confirmDelete(final TodoStore.Item item) {
        new AlertDialog.Builder(this)
                .setMessage(getString(R.string.delete_confirm, item.title))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    store.remove(item.id);
                    afterChange();
                })
                .show();
    }

    private void confirmDeleteNote(final TodoStore.Note note) {
        new AlertDialog.Builder(this)
                .setMessage(R.string.delete_note_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    store.removeNote(note.id);
                    afterChange();
                })
                .show();
    }

    private void afterChange() {
        render();
        WidgetCore.refreshAllAsync(this);
    }

    // ---------- 渲染 ----------

    private void render() {
        if (tab == TAB_TODO) {
            renderTodo();
        } else if (tab == TAB_QUADRANT) {
            renderQuadrant();
        } else {
            renderNotes();
        }
    }

    private void renderTodo() {
        // 未完成在上、已完成沉底（底层顺序不变，取消勾选会回到原位）
        List<TodoStore.Item> items = store.displayItems();
        list.removeAllViews();
        int done = 0;
        int undone = 0;
        for (TodoStore.Item item : items) {
            if (item.done) {
                done++;
            } else {
                undone++;
            }
        }
        for (int i = 0; i < items.size(); i++) {
            list.addView(buildTodoRow(items.get(i), i, undone));
        }
        emptyTodo.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        summary.setText(items.isEmpty()
                ? getString(R.string.summary_empty)
                : getString(R.string.summary, done, items.size()));
        summary.setVisibility(View.VISIBLE);
    }

    private View buildTodoRow(final TodoStore.Item item, final int index, final int undoneCount) {
        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(13), 0, dp(13));
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ImageView icon = new ImageView(this);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(21), dp(21)));
        icon.setImageResource(item.done ? p.checkIcon : p.ringIcon);
        icon.setContentDescription(getString(item.done ? R.string.cd_undo : R.string.cd_done));
        icon.setOnClickListener(v -> {
            store.toggle(item.id);
            afterChange();
        });
        row.addView(icon);

        TextView titleText = new TextView(this);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.leftMargin = dp(11);
        titleText.setLayoutParams(tp);
        titleText.setText(item.title);
        titleText.setTextSize(15f);
        titleText.setMaxLines(2);
        titleText.setTextColor(item.done ? p.done : p.item);
        if (item.done) {
            titleText.setPaintFlags(titleText.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        }
        row.addView(titleText);

        // 拖动排序手柄：只有未完成项可以拖，已完成项手柄置灰且不响应拖动
        TextView handle = new TextView(this);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(26), dp(30));
        hp.leftMargin = dp(6);
        handle.setLayoutParams(hp);
        handle.setText(R.string.drag_handle);
        handle.setTextSize(17f);
        handle.setGravity(Gravity.CENTER);
        handle.setTextColor(item.done ? p.ring : p.secondary);
        if (item.done) {
            handle.setVisibility(View.INVISIBLE);
        } else {
            handle.setContentDescription(getString(R.string.cd_drag));
            handle.setOnTouchListener(new DragTouchListener(row, index, undoneCount));
        }
        row.addView(handle);

        // 点整行进入编辑
        row.setOnClickListener(v -> showTodoDialog(item, TodoStore.Q_NONE));
        // 长按归入象限
        row.setOnLongClickListener(v -> {
            showItemMenu(item);
            return true;
        });
        return row;
    }

    /** 按住 ≡ 上下拖动排序：拖动中只移动视图，松手才写一次数据。 */
    private final class DragTouchListener implements View.OnTouchListener {
        private final View row;
        private final int startIndex;
        /** 可拖动范围：未完成项个数，拖动不会越过它们掉进已完成区。 */
        private final int dragCount;
        private int currentIndex;
        private float startRawY;
        private int step;
        private boolean dragging;
        /** 已经松过手（或已被取消）：后续由列表重建引发的 CANCEL 一律忽略，避免重复落盘。 */
        private boolean finished;

        DragTouchListener(View row, int index, int dragCount) {
            this.row = row;
            this.startIndex = index;
            this.currentIndex = index;
            this.dragCount = dragCount;
        }

        @Override
        public boolean onTouch(View v, MotionEvent event) {
            if (finished) {
                return true;
            }
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startRawY = event.getRawY();
                    currentIndex = startIndex;
                    step = row.getHeight() > 0 ? row.getHeight() : dp(46);
                    dragging = false;
                    activeDrag = this;
                    row.setAlpha(0.9f);
                    // 被拖的行浮到最上层，避免和让位的行叠在一起看不清
                    row.setTranslationZ(dp(8));
                    // 一路往上禁止外层 ScrollView 拦截，否则拖到一半会被抢走事件
                    ViewParent parent = row.getParent();
                    while (parent != null) {
                        parent.requestDisallowInterceptTouchEvent(true);
                        parent = parent.getParent();
                    }
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dy = event.getRawY() - startRawY;
                    if (!dragging && Math.abs(dy) < dp(4)) {
                        return true;
                    }
                    dragging = true;
                    int target = startIndex + Math.round(dy / step);
                    int count = Math.min(list.getChildCount(), dragCount);
                    if (target < 0) {
                        target = 0;
                    }
                    if (target > count - 1) {
                        target = count - 1;
                    }
                    if (target != currentIndex) {
                        currentIndex = target;
                        shiftRows();
                    }
                    row.setTranslationY(dy);
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (finished) {
                        return true;
                    }
                    finished = true;
                    if (activeDrag == this) {
                        activeDrag = null;
                    }
                    row.setAlpha(1f);
                    row.setTranslationY(0f);
                    row.setTranslationZ(0f);
                    resetRows();
                    final boolean moved = dragging && currentIndex != startIndex;
                    final int from = startIndex;
                    final int to = currentIndex;
                    // 关键：绝不能在触摸派发过程中重建列表。removeAllViews 会让框架给被拖的行
                    // 同步补发 ACTION_CANCEL，重入 renderTodo 会破坏 ViewGroup 的子视图数组，
                    // 下一帧遍历时读到 null 子视图直接崩溃（用户看到的就是“一拖就卡死”）。
                    list.post(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            // 整个拖动过程只落盘一次，且组件刷新放到后台
                            if (moved) {
                                store.moveDisplay(from, to);
                            }
                            renderTodo();
                            WidgetCore.refreshAllAsync(MainActivity.this);
                        }
                    });
                    return true;
                default:
                    return false;
            }
        }

        /** 让位效果：其余行上下平移一格，纯视图位移，不碰数据也不重建列表。 */
        private void shiftRows() {
            int count = list.getChildCount();
            for (int i = 0; i < count; i++) {
                View child = list.getChildAt(i);
                if (child == row) {
                    continue;
                }
                int shift = 0;
                if (startIndex < currentIndex && i > startIndex && i <= currentIndex) {
                    shift = -step;
                } else if (startIndex > currentIndex && i >= currentIndex && i < startIndex) {
                    shift = step;
                }
                child.setTranslationY(shift);
            }
        }

        private void resetRows() {
            int count = list.getChildCount();
            for (int i = 0; i < count; i++) {
                list.getChildAt(i).setTranslationY(0f);
            }
        }

        /** 被系统打断：复位视图，标记已结束（后续补发的 UP 不会落盘），顺序不变。 */
        private void abort() {
            finished = true;
            row.setAlpha(1f);
            row.setTranslationY(0f);
            row.setTranslationZ(0f);
            resetRows();
            dragging = false;
        }
    }

    /** 长按待办：归入象限 / 取消归类。 */
    private void showItemMenu(final TodoStore.Item item) {
        final String[] options = {
                getString(R.string.quad_1), getString(R.string.quad_2),
                getString(R.string.quad_3), getString(R.string.quad_4),
                getString(R.string.quadrant_none)};
        new AlertDialog.Builder(this)
                .setTitle(R.string.assign_quadrant)
                .setItems(options, (dialog, which) -> {
                    store.setQuadrant(item.id,
                            which < 4 ? which + 1 : TodoStore.Q_NONE);
                    afterChange();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void renderQuadrant() {
        quadGrid.removeAllViews();
        List<TodoStore.Item> items = store.items();
        for (int r = 0; r < 2; r++) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (r == 1) {
                lineParams.topMargin = dp(10);
            }
            line.setLayoutParams(lineParams);
            for (int c = 0; c < 2; c++) {
                final int quadrant = r * 2 + c + 1;
                LinearLayout cell = buildQuadrantCell(quadrant, items);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (c == 0) {
                    cp.rightMargin = dp(5);
                } else {
                    cp.leftMargin = dp(5);
                }
                line.addView(cell, cp);
            }
            quadGrid.addView(line);
        }
    }

    private LinearLayout buildQuadrantCell(int quadrant, List<TodoStore.Item> items) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setBackground(rounded(quadrant == highlightQuadrant
                ? mix(p.surface, p.accent, 0.22f) : p.alt, 16));
        cell.setPadding(dp(12), dp(12), dp(12), dp(12));

        TextView label = new TextView(this);
        label.setText(quadrantLabel(quadrant));
        label.setTextSize(11f);
        label.setTextColor(p.secondary);
        cell.addView(label);

        boolean any = false;
        for (final TodoStore.Item item : items) {
            if (item.quadrant != quadrant) {
                continue;
            }
            any = true;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(9), 0, 0);

            ImageView icon = new ImageView(this);
            icon.setLayoutParams(new LinearLayout.LayoutParams(dp(17), dp(17)));
            icon.setImageResource(item.done ? p.checkIcon : p.ringIcon);
            row.addView(icon);

            TextView tv = new TextView(this);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tp.leftMargin = dp(7);
            tv.setLayoutParams(tp);
            tv.setText(item.title);
            tv.setTextSize(13f);
            tv.setTextColor(item.done ? p.done : p.item);
            if (item.done) {
                tv.setPaintFlags(tv.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            }
            row.addView(tv);

            // 点条目编辑，长按移出象限
            row.setOnClickListener(v -> showTodoDialog(item, TodoStore.Q_NONE));
            row.setOnLongClickListener(v -> {
                store.setQuadrant(item.id, TodoStore.Q_NONE);
                afterChange();
                return true;
            });
            cell.addView(row);
        }

        if (!any) {
            TextView empty = new TextView(this);
            empty.setText("—");
            empty.setTextSize(13f);
            empty.setPadding(0, dp(9), 0, 0);
            empty.setTextColor(p.secondary);
            cell.addView(empty);
        }
        return cell;
    }

    private String quadrantLabel(int q) {
        switch (q) {
            case 1:
                return getString(R.string.quad_1);
            case 2:
                return getString(R.string.quad_2);
            case 3:
                return getString(R.string.quad_3);
            default:
                return getString(R.string.quad_4);
        }
    }

    private void renderNotes() {
        List<TodoStore.Note> notes = store.notes();
        notesList.removeAllViews();
        for (final TodoStore.Note note : notes) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(rounded(p.surface, 18));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.bottomMargin = dp(9);
            card.setLayoutParams(rp);
            card.setPadding(dp(14), dp(13), dp(14), dp(13));

            // 首行当标题，其余作为摘要
            String[] parts = splitNote(note.text);
            TextView head = new TextView(this);
            head.setText(parts[0]);
            head.setTextSize(15f);
            head.setMaxLines(1);
            head.setEllipsize(android.text.TextUtils.TruncateAt.END);
            head.setTextColor(p.item);
            head.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            card.addView(head);

            if (!parts[1].isEmpty()) {
                TextView body = new TextView(this);
                body.setText(parts[1]);
                body.setTextSize(13.5f);
                body.setMaxLines(3);
                body.setEllipsize(android.text.TextUtils.TruncateAt.END);
                body.setTextColor(p.secondary);
                body.setLineSpacing(dp(2), 1f);
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                bp.topMargin = dp(5);
                body.setLayoutParams(bp);
                card.addView(body);
            }

            TextView info = new TextView(this);
            info.setText(getString(R.string.note_meta, lineCount(note.text), charCount(note.text)));
            info.setTextSize(11f);
            info.setTextColor(p.secondary);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            ip.topMargin = dp(7);
            info.setLayoutParams(ip);
            card.addView(info);

            // 点卡片进整页编辑，长按删除
            card.setOnClickListener(v -> openNoteEditor(note.id));
            card.setOnLongClickListener(v -> {
                confirmDeleteNote(note);
                return true;
            });
            notesList.addView(card);
        }
        emptyNotes.setVisibility(notes.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /** 拆出「首行标题 + 其余正文」，首行为空时取第一个非空行。 */
    private String[] splitNote(String text) {
        int idx = text.indexOf('\n');
        String head;
        String body;
        if (idx < 0) {
            head = text.trim();
            body = "";
        } else {
            head = text.substring(0, idx).trim();
            body = text.substring(idx + 1).trim();
        }
        if (head.isEmpty() && !body.isEmpty()) {
            String[] lines = body.split("\n", 2);
            head = lines[0].trim();
            body = lines.length > 1 ? lines[1].trim() : "";
        }
        return new String[]{head, body};
    }

    private int lineCount(String text) {
        return text.trim().isEmpty() ? 0 : text.split("\n", -1).length;
    }

    private int charCount(String text) {
        return text.replaceAll("\\s", "").length();
    }

    // ---------- 工具 ----------

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private int mix(int base, int over, float ratio) {
        int r = Math.round(((base >> 16) & 0xFF) * (1 - ratio) + ((over >> 16) & 0xFF) * ratio);
        int g = Math.round(((base >> 8) & 0xFF) * (1 - ratio) + ((over >> 8) & 0xFF) * ratio);
        int b = Math.round((base & 0xFF) * (1 - ratio) + (over & 0xFF) * ratio);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private int dp(float value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }
}

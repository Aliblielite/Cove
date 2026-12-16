package com.cove.todo;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 本地数据：待办（含四象限归属）、笔记、组件配色主题，App 与小组件共用。 */
public final class TodoStore {

    /** 象限：0 未归类，1 重要且紧急，2 重要不紧急，3 紧急不重要，4 不重要不紧急。 */
    public static final int Q_NONE = 0;

    public static final class Item {
        public final long id;
        public final String title;
        public final boolean done;
        public final int quadrant;

        Item(long id, String title, boolean done, int quadrant) {
            this.id = id;
            this.title = title;
            this.done = done;
            this.quadrant = quadrant;
        }
    }

    public static final class Note {
        public final long id;
        public final String text;

        Note(long id, String text) {
            this.id = id;
            this.text = text;
        }
    }

    private static final String PREF = "cove";
    private static final String KEY_ITEMS = "items";
    private static final String KEY_NOTES = "notes";
    private static final String KEY_NEXT_ID = "next_id";
    private static final String KEY_NEXT_NOTE_ID = "next_note_id";
    private static final String KEY_THEME = "theme";
    private static final String KEY_LANG = "lang";

    private static TodoStore sInstance;

    private final SharedPreferences prefs;

    private TodoStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static synchronized TodoStore get(Context context) {
        if (sInstance == null) {
            sInstance = new TodoStore(context);
        }
        return sInstance;
    }

    // ---------- 待办 ----------

    public List<Item> items() {
        List<Item> out = new ArrayList<>();
        String raw = prefs.getString(KEY_ITEMS, null);
        if (raw == null) {
            return out;
        }
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new Item(o.optLong("id"), o.optString("title"),
                        o.optBoolean("done"), o.optInt("q", Q_NONE)));
            }
        } catch (JSONException ignored) {
            // 数据损坏按空列表处理
        }
        return out;
    }

    /**
     * 展示顺序：未完成在上、已完成沉底，两组内部都保持原始顺序。
     * 落盘顺序始终不变，所以取消勾选后会回到原来的位置，不会跑到末尾。
     */
    public List<Item> displayItems() {
        List<Item> raw = items();
        List<Item> out = new ArrayList<>(raw.size());
        for (Item it : raw) {
            if (!it.done) {
                out.add(it);
            }
        }
        for (Item it : raw) {
            if (it.done) {
                out.add(it);
            }
        }
        return out;
    }

    public void add(String title) {
        add(title, Q_NONE);
    }

    public void add(String title, int quadrant) {
        String t = title == null ? "" : title.trim();
        if (t.isEmpty()) {
            return;
        }
        List<Item> list = items();
        long id = prefs.getLong(KEY_NEXT_ID, 1L);
        list.add(new Item(id, t, false, quadrant));
        prefs.edit().putLong(KEY_NEXT_ID, id + 1).putString(KEY_ITEMS, itemsJson(list)).commit();
    }

    /** 修改待办标题。 */
    public void updateTitle(long id, String title) {
        String t = title == null ? "" : title.trim();
        if (t.isEmpty()) {
            return;
        }
        List<Item> next = new ArrayList<>();
        for (Item it : items()) {
            next.add(it.id == id ? new Item(it.id, t, it.done, it.quadrant) : it);
        }
        prefs.edit().putString(KEY_ITEMS, itemsJson(next)).commit();
    }

    public void toggle(long id) {
        List<Item> next = new ArrayList<>();
        for (Item it : items()) {
            next.add(it.id == id ? new Item(it.id, it.title, !it.done, it.quadrant) : it);
        }
        prefs.edit().putString(KEY_ITEMS, itemsJson(next)).commit();
    }

    public void remove(long id) {
        List<Item> next = new ArrayList<>();
        for (Item it : items()) {
            if (it.id != id) {
                next.add(it);
            }
        }
        prefs.edit().putString(KEY_ITEMS, itemsJson(next)).commit();
    }

    /**
     * 拖动排序：from / to 都是「展示顺序」里的下标（未完成区）。
     * 只允许未完成项之间互换，按目标项的位置把条目挪进原始列表，
     * 已完成项与未完成项在原始列表里的相对位置不会因为拖动被破坏。
     */
    public void moveDisplay(int from, int to) {
        List<Item> list = items();
        List<Item> display = displayItems();
        if (from < 0 || from >= display.size() || to < 0 || to >= display.size() || from == to) {
            return;
        }
        Item moved = display.get(from);
        Item target = display.get(to);
        if (moved.done || target.done) {
            return;
        }
        int rawFrom = indexOf(list, moved.id);
        if (rawFrom < 0) {
            return;
        }
        list.remove(rawFrom);
        int rawTarget = indexOf(list, target.id);
        if (rawTarget < 0) {
            return;
        }
        // 往下拖放到目标之后，往上拖插到目标之前
        list.add(from < to ? rawTarget + 1 : rawTarget, moved);
        prefs.edit().putString(KEY_ITEMS, itemsJson(list)).commit();
    }

    private static int indexOf(List<Item> list, long id) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == id) {
                return i;
            }
        }
        return -1;
    }

    /** 归入象限，q 传 0 表示取消归类。 */
    public void setQuadrant(long id, int q) {
        List<Item> next = new ArrayList<>();
        for (Item it : items()) {
            next.add(it.id == id ? new Item(it.id, it.title, it.done, q) : it);
        }
        prefs.edit().putString(KEY_ITEMS, itemsJson(next)).commit();
    }

    // ---------- 笔记 ----------

    public List<Note> notes() {
        List<Note> out = new ArrayList<>();
        String raw = prefs.getString(KEY_NOTES, null);
        if (raw == null) {
            return out;
        }
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                out.add(new Note(o.optLong("id"), o.optString("text")));
            }
        } catch (JSONException ignored) {
        }
        return out;
    }

    public void addNote(String text) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            return;
        }
        List<Note> list = notes();
        long id = prefs.getLong(KEY_NEXT_NOTE_ID, 1L);
        // 新笔记放最前面，符合速记习惯
        list.add(0, new Note(id, t));
        prefs.edit().putLong(KEY_NEXT_NOTE_ID, id + 1).putString(KEY_NOTES, notesJson(list)).commit();
    }

    public void removeNote(long id) {
        List<Note> next = new ArrayList<>();
        for (Note n : notes()) {
            if (n.id != id) {
                next.add(n);
            }
        }
        prefs.edit().putString(KEY_NOTES, notesJson(next)).commit();
    }

    /** 修改笔记内容。 */
    public void updateNote(long id, String text) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            return;
        }
        List<Note> next = new ArrayList<>();
        for (Note n : notes()) {
            next.add(n.id == id ? new Note(n.id, t) : n);
        }
        prefs.edit().putString(KEY_NOTES, notesJson(next)).commit();
    }

    // ---------- 配色主题（0 浅色，1 深色，默认浅色） ----------

    public static final int THEME_LIGHT = 0;
    public static final int THEME_DARK = 1;

    public int theme() {
        return prefs.getInt(KEY_THEME, THEME_LIGHT) == THEME_DARK ? THEME_DARK : THEME_LIGHT;
    }

    public void setTheme(int theme) {
        prefs.edit().putInt(KEY_THEME, theme == THEME_DARK ? THEME_DARK : THEME_LIGHT).commit();
    }

    // ---------- 语言（0 跟随系统，1 中文，2 English） ----------

    public static final int LANG_SYSTEM = 0;
    public static final int LANG_ZH = 1;
    public static final int LANG_EN = 2;

    public int language() {
        int lang = prefs.getInt(KEY_LANG, LANG_SYSTEM);
        return lang == LANG_ZH || lang == LANG_EN ? lang : LANG_SYSTEM;
    }

    public void setLanguage(int lang) {
        prefs.edit().putInt(KEY_LANG,
                lang == LANG_ZH || lang == LANG_EN ? lang : LANG_SYSTEM).commit();
    }

    // ---------- 序列化 ----------

    private static String itemsJson(List<Item> list) {
        JSONArray arr = new JSONArray();
        for (Item it : list) {
            JSONObject o = new JSONObject();
            try {
                o.put("id", it.id);
                o.put("title", it.title);
                o.put("done", it.done);
                o.put("q", it.quadrant);
                arr.put(o);
            } catch (JSONException ignored) {
            }
        }
        return arr.toString();
    }

    private static String notesJson(List<Note> list) {
        JSONArray arr = new JSONArray();
        for (Note n : list) {
            JSONObject o = new JSONObject();
            try {
                o.put("id", n.id);
                o.put("text", n.text);
                arr.put(o);
            } catch (JSONException ignored) {
            }
        }
        return arr.toString();
    }
}

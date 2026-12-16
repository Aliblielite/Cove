package com.cove.todo;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 笔记整页编辑：多行输入占满剩余高度，键盘弹出时页面跟着上移不遮挡。
 * 顶部取消 / 保存，返回键等同于取消（有改动时先确认），已有笔记可删除。
 */
public class NoteEditorActivity extends Activity {

    static final String EXTRA_NOTE_ID = "note_id";

    private TodoStore store;
    private WidgetCore.Palette p;

    private EditText input;
    private TextView title;
    private TextView meta;
    private TextView save;
    private TextView cancel;
    private TextView delete;

    /** -1 表示新建，否则是编辑已有笔记。 */
    private long noteId = -1;
    /** 打开时的原始内容，用来判断有没有改动。 */
    private String original = "";

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = TodoStore.get(this);
        p = WidgetCore.ui(this);
        setTheme(p.light ? android.R.style.Theme_DeviceDefault_Light_NoActionBar
                : android.R.style.Theme_DeviceDefault_NoActionBar);
        setContentView(R.layout.activity_note_edit);

        noteId = getIntent().getLongExtra(EXTRA_NOTE_ID, -1);
        if (noteId > 0) {
            for (TodoStore.Note note : store.notes()) {
                if (note.id == noteId) {
                    original = note.text;
                    break;
                }
            }
        }

        input = findViewById(R.id.ne_input);
        title = findViewById(R.id.ne_title);
        meta = findViewById(R.id.ne_meta);
        save = findViewById(R.id.ne_save);
        cancel = findViewById(R.id.ne_cancel);
        delete = findViewById(R.id.ne_delete);

        findViewById(R.id.ne_root).setBackgroundColor(p.page);
        title.setTextColor(p.title);
        meta.setTextColor(p.secondary);
        cancel.setTextColor(p.secondary);
        save.setTextColor(p.accent);
        save.setTypeface(android.graphics.Typeface.create("sans-serif-medium",
                android.graphics.Typeface.NORMAL));
        delete.setTextColor(p.light ? 0xFFB3261E : 0xFFF2B8B5);
        input.setTextColor(p.item);
        input.setHintTextColor(p.secondary);

        title.setText(noteId > 0 ? R.string.note_editor_edit : R.string.note_editor_new);
        delete.setVisibility(noteId > 0 ? View.VISIBLE : View.GONE);

        input.setText(original);
        input.setSelection(input.getText().length());
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateMeta(s.toString());
            }
        });
        updateMeta(original);

        save.setOnClickListener(v -> saveAndFinish());
        cancel.setOnClickListener(v -> confirmDiscard());
        delete.setOnClickListener(v -> confirmDelete());

        // 键盘不遮挡：adjustResize + 自动聚焦
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        input.requestFocus();
        input.post(() -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
            }
        });
    }

    @Override
    public void onBackPressed() {
        confirmDiscard();
    }

    private void updateMeta(String text) {
        meta.setText(getString(R.string.note_meta, lineCount(text), charCount(text)));
    }

    private static int lineCount(String text) {
        if (text.trim().isEmpty()) {
            return 0;
        }
        return text.split("\n", -1).length;
    }

    private static int charCount(String text) {
        return text.replaceAll("\\s", "").length();
    }

    private void saveAndFinish() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) {
            Toast.makeText(this, R.string.note_empty_skip, Toast.LENGTH_SHORT).show();
            return;
        }
        if (noteId > 0) {
            store.updateNote(noteId, text);
        } else {
            store.addNote(text);
        }
        WidgetCore.refreshAllAsync(this);
        finish();
    }

    /** 有改动时先确认，避免返回键误丢内容。 */
    private void confirmDiscard() {
        String now = input.getText().toString().trim();
        if (now.equals(original.trim())) {
            finish();
            return;
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle(R.string.note_discard_title)
                .setMessage(R.string.note_discard_message)
                .setNegativeButton(R.string.note_keep_editing, null)
                .setPositiveButton(R.string.note_discard, (d, w) -> finish())
                .show();
    }

    private void confirmDelete() {
        new android.app.AlertDialog.Builder(this)
                .setMessage(R.string.delete_note_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    store.removeNote(noteId);
                    WidgetCore.refreshAllAsync(this);
                    finish();
                })
                .show();
    }
}

package com.cove.todo;

import android.content.Context;
import android.content.res.Configuration;

import java.util.Locale;

/**
 * 语言：默认跟随系统，也可以在 App 内手动选中文 / English。
 * 手动选择时给 Context 包一层对应的 locale，App（含对话框、Toast）与小组件文案都走这套资源。
 */
final class Lang {

    private Lang() {
    }

    /** 未手动选择语言时原样返回，系统切换语言会正常跟随。 */
    static Context wrap(Context base) {
        int lang = TodoStore.get(base).language();
        Locale locale = lang == TodoStore.LANG_EN ? Locale.ENGLISH
                : lang == TodoStore.LANG_ZH ? Locale.SIMPLIFIED_CHINESE : null;
        if (locale == null) {
            return base;
        }
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(locale);
        return base.createConfigurationContext(config);
    }
}

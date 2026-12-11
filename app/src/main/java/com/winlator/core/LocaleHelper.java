package com.winlator.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.LocaleList;

import java.util.Locale;

public class LocaleHelper {
    private static final String[] supportedLocales = {"en_US", "zh_CN"};

    public static int getLocaleIndex(Context context) {
        Configuration configuration = context.getResources().getConfiguration();
        LocaleList localeList = configuration.getLocales();
        String locale = !localeList.isEmpty() ? localeList.get(0).toString() : "";

        for (int i = 0; i < supportedLocales.length; i++) {
            if (locale.startsWith(supportedLocales[i].substring(0, 2))) return i;
        }
        return 0;
    }

    public static Context setSystemLocale(Context context) {
        SharedPreferences preferences = MmkvPreferences.getDefault();
        int index = preferences.getInt("lc_index", -1);

        if (index < 0 || index >= supportedLocales.length) return context;
        Locale locale = new Locale(supportedLocales[index].substring(0, 2));
        Locale.setDefault(locale);

        Configuration configuration = context.getResources().getConfiguration();
        configuration.setLocale(locale);
        configuration.setLayoutDirection(locale);
        return context.createConfigurationContext(configuration);
    }

    public static void setEnvVars(EnvVars envVars) {
        // 对齐 WinNative：imagefs 未内置 locale 数据，设置真实 locale（如 zh_CN.UTF-8）会导致
        // setlocale() 失败并回退到 "C"（纯 ASCII），使 Wine 命令行中的非 ASCII 路径乱码。
        // 因此 LC_ALL 固定为始终可用的 C.UTF-8，app 语言写入 LANG。
        envVars.put("LC_ALL", "C.UTF-8");
        envVars.put("LANG", getAppLanguageLocale());
    }

    private static String getAppLanguageLocale() {
        int index = MmkvPreferences.getDefault().getInt("lc_index", -1);
        String localeName;
        if (index >= 0 && index < supportedLocales.length) {
            localeName = supportedLocales[index];
        } else {
            Locale locale = Locale.getDefault();
            localeName = locale.toString().startsWith("zh") ? "zh_CN" : "en_US";
        }
        return localeName + ".UTF-8";
    }
}
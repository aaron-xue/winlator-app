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
        // LC_ALL 根据设置中的语言选项赋值：中文 zh_CN.UTF-8，English en_US.UTF-8。
        String locale = getAppLanguageLocale();
        envVars.put("LC_ALL", locale);
        envVars.put("LANG", locale);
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
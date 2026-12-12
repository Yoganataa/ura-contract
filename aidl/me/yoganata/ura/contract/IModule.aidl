/*
 * Ura module contract, version 1.
 * Copy unchanged into app/src/main/aidl/me/yoganata/ura/contract/.
 */
package me.yoganata.ura.contract;

interface IModule {
    const int THEME_LIGHT = 0;
    const int THEME_DARK = 1;

    void setTheme(int mode);
    void setLanguage(String tag);
}

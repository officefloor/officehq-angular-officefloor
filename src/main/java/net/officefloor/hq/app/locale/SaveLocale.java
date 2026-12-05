package net.officefloor.hq.app.locale;

import net.officefloor.plugin.variable.Val;

/** Saves the user's locale (no audit line). */
public class SaveLocale {
    public void save(@Val UserLocale locale, LocaleRepository repository) {
        repository.save(locale.user(), locale.locale());
    }
}

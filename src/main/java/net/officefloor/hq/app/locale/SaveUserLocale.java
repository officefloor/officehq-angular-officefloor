package net.officefloor.hq.app.locale;

import net.officefloor.plugin.variable.Val;

/** Save the user's locale. It is a preference of the screen, so it writes no audit line. */
public class SaveUserLocale {
    public void save(@Val UserLocaleResponse chosen, LocaleRepository repository) {
        repository.save(chosen.user(), chosen.locale());
    }
}

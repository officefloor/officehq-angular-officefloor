package net.officefloor.hq.app.user;

import net.officefloor.plugin.variable.Val;

/** Keep the user's locale, replacing any they chose before. Not audited. */
public class SaveLocale {

    public void save(@Val UserPref choice, UserPrefRepository repository) {
        repository.save(choice);
    }
}

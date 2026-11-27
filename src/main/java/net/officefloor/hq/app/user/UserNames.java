package net.officefloor.hq.app.user;

import net.officefloor.hq.app.sheet.InvalidSheetException;

/** Checks a user name given in a path. */
final class UserNames {

    private UserNames() {
    }

    static String check(String user) throws InvalidSheetException {
        String name = user == null ? "" : user.trim();
        if (name.isEmpty() || name.length() > 200) {
            throw new InvalidSheetException("A user name of at most 200 characters is required.");
        }
        return name;
    }
}

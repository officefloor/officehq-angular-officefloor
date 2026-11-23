package net.officefloor.hq.app.setting;

import java.util.Optional;

/** The role rules that look past the assigned role: a delegation in force makes its user a steward. */
public interface SheetRoleRepositoryCustom {

    /** The user's role on the sheet: steward while a delegation to them covers the sheet's today,
     *  else the one assigned, or clerk when none is. */
    String roleOf(String sheetId, String user);

    /** The steward who delegated to the user by a delegation covering the sheet's today (the latest
     *  made when several do), or empty when none does. */
    Optional<String> delegatorOf(String sheetId, String user);
}

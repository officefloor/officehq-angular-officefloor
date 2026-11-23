package net.officefloor.hq.app.sheet;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.plugin.variable.Val;

/** Archive the sheet: only a steward may, and only once. Records SHEET_ARCHIVED once written. */
public class ArchiveSheet {

    public void archive(@Val Sheet sheet, SheetRepository repository, SheetRoleRepository roles, Audit audit,
            HttpServletRequest http) throws ArchiveRefusedException {
        String user = Audit.user(http);
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), user))) {
            throw new ArchiveRefusedException("Only a steward may archive the sheet.");
        }
        if (sheet.isArchived()) {
            throw new ArchiveRefusedException("The sheet is archived already.");
        }
        sheet.setArchived(true);
        repository.saveAndFlush(sheet);
        audit.change("SHEET_ARCHIVED", sheet.getId(), user);
    }
}

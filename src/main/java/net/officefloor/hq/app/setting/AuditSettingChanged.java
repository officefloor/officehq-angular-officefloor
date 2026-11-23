package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/** Record the clerk limit saved in the audit file (once the change is written); blank when no limit. */
public class AuditSettingChanged {

    public void audit(@Val SettingsInput input, @Val Sheet sheet, SheetRepository repository, Audit audit,
            HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        audit.change("SETTING_CHANGED", sheet.getId(), Audit.user(http), "key=clerk-limit",
                "value=" + (input.clerkLimit() == null ? "" : input.clerkLimit().toPlainString()));
    }
}

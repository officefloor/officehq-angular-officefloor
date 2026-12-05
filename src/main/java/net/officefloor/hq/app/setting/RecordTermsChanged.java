package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the terms just saved (SETTING_CHANGED key=terms value=<days>); the sheet goes on to audit the figures it moved. */
public class RecordTermsChanged {
    public Sheet record(@Val Terms terms, @Val Sheet sheet, @Val SettingFrom from, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                from.after("key=terms", "value=" + terms.days())));
        return sheet;
    }
}

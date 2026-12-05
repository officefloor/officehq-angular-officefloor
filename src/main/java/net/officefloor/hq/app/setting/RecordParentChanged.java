package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the parent just saved (SETTING_CHANGED key=parent value=<sheet id>, blank for none); the sheet goes on to audit the figures it moved. */
public class RecordParentChanged {
    public Sheet record(@Val Parent parent, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                "key=parent", "value=" + (parent.sheetId() == null ? "" : parent.sheetId())));
        return sheet;
    }
}

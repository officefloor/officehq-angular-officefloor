package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Audits a grade's terms just saved (SETTING_CHANGED key=terms-<grade> value=<days>; value blank when cleared).
 * A claim's due-by is fixed when it is created, so no figure moves.
 */
public class RecordGradeTermsChanged {
    public void record(@Val GradeTerms terms, @Val Sheet sheet, @Val SettingFrom from, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                from.after("key=terms-" + terms.grade(), "value=" + (terms.days() == null ? "" : terms.days()))));
    }
}

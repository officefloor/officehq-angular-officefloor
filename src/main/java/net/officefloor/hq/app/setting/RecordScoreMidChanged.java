package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the mid score threshold just saved (SETTING_CHANGED key=score-mid value=<n>, blank for none). */
public class RecordScoreMidChanged {
    public void record(@Val ScoreMid threshold, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                "key=score-mid", "value=" + (threshold.value() == null ? "" : threshold.value().toString())));
    }
}

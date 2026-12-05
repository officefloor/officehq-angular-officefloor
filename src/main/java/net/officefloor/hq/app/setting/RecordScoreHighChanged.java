package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the high score threshold just saved (SETTING_CHANGED key=score-high value=<n>, blank for none). */
public class RecordScoreHighChanged {
    public void record(@Val ScoreHigh threshold, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                "key=score-high", "value=" + (threshold.value() == null ? "" : threshold.value().toString())));
    }
}

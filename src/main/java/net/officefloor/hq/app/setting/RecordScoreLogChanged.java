package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the score log switch just saved (SETTING_CHANGED key=score-log value=on, blank when off). */
public class RecordScoreLogChanged {
    public void record(@Val ScoreLog log, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                "key=score-log", "value=" + (log.on() ? "on" : "")));
    }
}

package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the policy date just saved (SETTING_CHANGED key=policy-date value=<date>, blank when none); the sheet goes on to audit the figures it moved. */
public class RecordPolicyDateChanged {
    public Sheet record(@Val PolicyDate policyDate, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                "key=policy-date", "value=" + (policyDate.date() == null ? "" : policyDate.date().toString())));
        return sheet;
    }
}

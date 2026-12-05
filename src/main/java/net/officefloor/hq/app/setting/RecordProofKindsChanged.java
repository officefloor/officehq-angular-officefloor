package net.officefloor.hq.app.setting;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Audits the proof kinds just saved (SETTING_CHANGED key=proof-kinds value=<list>, blank for none). */
public class RecordProofKindsChanged {
    public void record(@Val ProofKinds kinds, @Val Sheet sheet, HttpServletRequest request, Audit audit) {
        audit.record(AuditLine.of("SETTING_CHANGED", sheet.id(), AuditLine.user(request),
                "key=proof-kinds", "value=" + kinds.text()));
    }
}

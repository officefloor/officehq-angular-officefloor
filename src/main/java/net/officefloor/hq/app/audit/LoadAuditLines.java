package net.officefloor.hq.app.audit;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Reads the sheet's lines from the audit file (it is not a second record), optionally about one person. */
public class LoadAuditLines {
    public void load(@PathVariable("sheetId") String sheetId,
            @RequestParam(name = "name", required = false) String name, Audit audit,
            Out<AuditLinesResponse> out) {
        out.set(new AuditLinesResponse(audit.linesFor(sheetId.trim(), name)));
    }
}

package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;

/**
 * Audits the transfer on both sheets: this sheet PERSON_TRANSFERRED name= to= then its rollup lines (the person
 * leaving counts as a move), the other PERSON_TRANSFERRED name= from= (then
 * PERSON_MERGED from= into= when they merged into someone there) then its rollup lines; the person as they
 * now are on the other sheet goes on.
 */
public class RecordPersonTransferred {
    public Person record(@Parameter PersonTransferred transferred, @Val Figures before, HttpServletRequest request,
            Audit audit, Rollup rollup) {
        String user = AuditLine.user(request);
        Person from = transferred.from();
        Person to = transferred.to();
        audit.record(AuditLine.of("PERSON_TRANSFERRED", from.sheetId(), user, "name=" + from.name(),
                "to=" + to.sheetId()));
        rollup.record(from.sheetId(), user, before, true);
        audit.record(AuditLine.of("PERSON_TRANSFERRED", to.sheetId(), user, "name=" + from.name(),
                "from=" + from.sheetId()));
        if (transferred.merged()) {
            audit.record(AuditLine.of("PERSON_MERGED", to.sheetId(), user, "from=" + from.name(),
                    "into=" + to.name()));
        }
        rollup.record(to.sheetId(), user, transferred.targetBefore());
        return to;
    }
}

package net.officefloor.hq.app.opening;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Adds each checked line's amount to the person's opening for the period, in order, auditing OPENING_SET for each.
 * How many lines went through goes on.
 */
public class SetImportedOpenings {
    public OpeningImportResponse set(@Val CheckedOpenings checked, @Val Sheet sheet, OpeningRepository repository,
            HttpServletRequest request, Audit audit) {
        String user = AuditLine.user(request);
        for (CheckedOpenings.Line line : checked.lines()) {
            repository.add(sheet.id(), line.person().id(), line.period().id(), line.cents());
            audit.record(AuditLine.of("OPENING_SET", sheet.id(), user, "name=" + line.person().name(),
                    "period=" + line.period().name(), "amount=" + Claim.money(line.cents())));
        }
        return new OpeningImportResponse(checked.lines().size());
    }
}

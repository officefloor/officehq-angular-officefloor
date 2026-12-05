package net.officefloor.hq.app.sheet;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimLocks;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.plugin.variable.Val;

/**
 * Stores the sheet's new today (a change releases every claim lock on it); the sheet as it now is goes to the next
 * step. When today actually changes, first (while the score log switch is on) audits one SCORE per person, in list
 * order, with their score as it stood on the day being left; then audits one SNAPSHOT per person, in list order, with their due-total as it
 * stood on the day being left, and stores it on the person with that day. The sheet's history takes its snapshot
 * once the new today is stored, so the sheet as of the day being left does not show those snapshots.
 */
public class ApplyToday {
    public Sheet apply(@Val LocalDate today, @Val Sheet sheet, @Val Figures before, SheetRepository repository,
            net.officefloor.hq.app.person.PersonRepository people,
            ClaimLocks locks, HttpServletRequest request, Audit audit,
            net.officefloor.hq.app.history.SheetHistory history,
            net.officefloor.hq.app.setting.SettingsRepository settings) {
        boolean recorded = false;
        if (!today.toString().equals(sheet.today())) {
            String user = AuditLine.user(request);
            LocalDate left = sheet.today() == null ? null : LocalDate.parse(sheet.today());
            if (settings.scoreLog(sheet.id())) {
                for (Figures.PersonFigures p : before.people().values()) {
                    audit.recordUncaptured(AuditLine.of("SCORE", sheet.id(), user, "name=" + p.name(),
                            "score=" + p.score()));
                }
            }
            for (java.util.Map.Entry<Long, Figures.PersonFigures> e : before.people().entrySet()) {
                Figures.PersonFigures p = e.getValue();
                if (left != null) people.addSnapshot(e.getKey(), left, p.due());
                recorded = true;
                audit.recordUncaptured(AuditLine.of("SNAPSHOT", sheet.id(), user, "name=" + p.name(),
                        "due-total=" + (p.due() == null ? "n/a" : Claim.money(p.due()))));
            }
            locks.releaseAll(sheet.id());
        }
        repository.setToday(sheet.id(), today);
        if (recorded) history.capture(sheet.id());
        return new Sheet(sheet.id(), today, sheet.archived());
    }
}

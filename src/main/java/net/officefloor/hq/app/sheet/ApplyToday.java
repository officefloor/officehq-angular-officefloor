package net.officefloor.hq.app.sheet;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.history.SheetHistories;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.plugin.variable.Val;

/** Set the sheet's today. A change of today first keeps the sheet's state as it stood at the end of the
 *  today it leaves (for statements taken as of a date and the as-of view), then releases every claim editor's lock on the
 *  sheet, and writes one SNAPSHOT line per person (in list order) with their due-total as it stood on the
 *  day being left (preceded, while the score log is on, by one SCORE line per person in list order with
 *  their score as it stood on the day being left), before any period closes and before the change's rollup lines. */
public class ApplyToday {

    public void apply(@Val LocalDate today, @Val Sheet sheet, SheetRepository repository, ClaimRepository claims,
            SheetHistories history, @Val RollupSnapshot before, Audit audit, HttpServletRequest http,
            net.officefloor.hq.app.person.PersonRepository people,
            net.officefloor.hq.app.setting.SheetRoleRepository roles) throws InvalidTodayException {
        String role = roles.roleOf(sheet.getId(), Audit.user(http));
        if (!sheet.allows("today", role)) {
            throw new InvalidTodayException("A " + role + " may not change the sheet's today.");
        }
        if (!today.equals(sheet.getToday())) {
            String user = Audit.user(http);
            history.hold(sheet); // the state as it stood at the end of the day left, before its snapshot lines
            if (sheet.isScoreLog()) {
                for (RollupSnapshot.Figures person : before.people().values()) {
                    audit.change("SCORE", sheet.getId(), user, "name=" + person.name(), "score=" + person.score());
                }
            }
            for (java.util.Map.Entry<Long, RollupSnapshot.Figures> entry : before.people().entrySet()) {
                RollupSnapshot.Figures person = entry.getValue();
                people.findById(entry.getKey()).ifPresent(p -> {
                    p.snapshot(sheet.getToday(), person.dueTotal());
                    people.save(p);
                });
                audit.change("SNAPSHOT", sheet.getId(), user, "name=" + person.name(),
                        "due-total=" + person.dueTotal());
            }
            for (Claim claim : claims.findBySheetIdOrderByIdDesc(sheet.getId())) {
                if (claim.getLockedBy() != null) {
                    claim.setLockedBy(null);
                    claims.save(claim);
                }
            }
        }
        sheet.setToday(today);
        repository.save(sheet);
    }
}

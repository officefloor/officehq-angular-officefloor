package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupLines;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Give each selected person on the sheet, in list order (by position), the hold exactly as the row's
 *  hold would (see {@link HoldPerson}), each as its own change: its PERSON_HELD line, then the ROLLUP and
 *  TOTALS lines it moved. A selected id not on the sheet is skipped. On an archived sheet, or for a
 *  viewer, nobody is held (0) and nothing is written. */
public class BulkHoldPeople {

    public void hold(@Val BulkHoldInput selected, @Val Sheet sheet, PersonRepository people,
            ClaimRepository claims, RateRepository rates, StatementRepository statements, Audit audit,
            SheetRoleRepository roles, HttpServletRequest http, Out<BulkHoldResult> resultOut)
            throws InvalidPersonException {
        String user = Audit.user(http);
        if (sheet.isArchived() || SheetRole.VIEWER.equals(roles.roleOf(sheet.getId(), user))) {
            resultOut.set(new BulkHoldResult(0));
            return;
        }
        HoldInput input = selected.hold();
        if (input.from() == null && input.to() != null && input.to().isBefore(sheet.getToday())) {
            throw new InvalidPersonException("The hold's to-date must not be before its from-date.");
        }
        Set<Long> ids = new HashSet<>(selected.personIds());
        int held = 0;
        for (Person person : people.findBySheetIdOrderByPositionAscIdAsc(sheet.getId())) {
            if (!ids.contains(person.getId())) {
                continue;
            }
            RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
            PersonHold hold = new PersonHold(input.from() == null ? sheet.getToday() : input.from(), input.to());
            person.addHold(hold);
            people.save(person);
            people.flush();
            audit.change("PERSON_HELD", sheet.getId(), user, "name=" + person.getName(), "from=" + hold.getFrom());
            RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit, user);
            held++;
        }
        resultOut.set(new BulkHoldResult(held));
    }
}

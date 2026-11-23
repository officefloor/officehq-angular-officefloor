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

/** Retire each selected person on the sheet, in list order (by position), from the date exactly as
 *  the row's retire would (see {@link RetirePerson}), each as its own change: its PERSON_RETIRED line,
 *  then the ROLLUP and TOTALS lines it moved. A selected id not on the sheet is skipped. On an archived
 *  sheet, or for a viewer, nobody is retired (0) and nothing is written. */
public class BulkRetirePeople {

    public void retire(@Val BulkRetireRequest selected, @Val Sheet sheet, PersonRepository people,
            ClaimRepository claims, RateRepository rates, StatementRepository statements, Audit audit,
            SheetRoleRepository roles, HttpServletRequest http, Out<BulkRetireResult> resultOut) {
        String user = Audit.user(http);
        if (sheet.isArchived() || SheetRole.VIEWER.equals(roles.roleOf(sheet.getId(), user))) {
            resultOut.set(new BulkRetireResult(0));
            return;
        }
        Set<Long> ids = new HashSet<>(selected.personIds());
        RetireInput input = new RetireInput(selected.fromDate());
        int retired = 0;
        for (Person person : people.findBySheetIdOrderByPositionAscIdAsc(sheet.getId())) {
            if (!ids.contains(person.getId())) {
                continue;
            }
            RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
            person.setRetiredFrom(input.fromOn(sheet));
            people.save(person);
            people.flush();
            audit.change("PERSON_RETIRED", sheet.getId(), user,
                    "name=" + person.getName(), "from=" + person.getRetiredFrom());
            RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit, user);
            retired++;
        }
        resultOut.set(new BulkRetireResult(retired));
    }
}

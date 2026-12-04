package net.officefloor.hq.app.quickadd;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimFields;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/quick-add: a DRAFT claim of the amount, dated the sheet's today with an
 * empty note, for the named person, adding them (with the sheet's default grade; blank: A) first when the name is not on the sheet.
 * It is one change: every refusal is decided before anything is written or audited, and the whole
 * runs in one transaction.
 */
public class QuickAdd {
    public void add(@PathVariable("sheetId") String sheetId, @Val QuickAddFields fields, PersonStore people,
            ClaimStore claims, PeriodStore periods, SheetStore sheets,
            net.officefloor.hq.app.settings.SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<QuickAddResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        LocalDate today = settings.claimDate(sheet); // the entry date while set, else the sheet's today
        Person person = people.findByName(sheet, fields.person().name());
        // judged by the period of the due-by the claim would be fixed with
        periods.refuseIfClosed(sheet, person != null ? claims.dueByFor(sheet, person.id(), today)
                : fields.person().terms() != null ? claims.businessDaysAfter(sheet, today, fields.person().terms())
                : claims.dueByForGrade(sheet, fields.person().grade(), today));
        if (person != null) {
            people.refuseIfRetiredBefore(sheet, person.id(), today);
        }
        if (person == null) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            person = people.add(sheet, fields.person());
            audit.record("PERSON_ADDED sheet=" + sheet + " by=" + by + " name=" + person.name() + " grade="
                    + person.grade());
            rollup.report(sheet, by, before);
        }

        Rollup.Snapshot before = rollup.snapshot(sheet);
        Claim added = claims.add(sheet, person.id(),
                fields.claim().dated(today), by);
        audit.record("CLAIM_ADDED sheet=" + sheet + " by=" + by + " person=" + person.name() + " amount="
                + added.amount() + " date=" + added.date());
        if (added.lateEntry()) {
            audit.record("LATE_ENTRY sheet=" + sheet + " by=" + by + " person=" + person.name()
                    + " amount=" + added.amount() + " date=" + added.date());
        }
        rollup.report(sheet, by, before);
        response.send(new QuickAddResult(person, added));
    }
}

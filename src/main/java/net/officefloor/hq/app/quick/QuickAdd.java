package net.officefloor.hq.app.quick;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimFields;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonFields;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonRequest;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Quick-add a DRAFT claim by the person's name: dated the entry date while set, else the sheet's today, with an empty note. A name
 * not on the sheet adds the person first, with the sheet's default grade (A unless set). One change: every check runs before anything
 * is written, so a refusal leaves no new person behind and writes nothing.
 */
public class QuickAdd {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody QuickAddRequest request,
            SheetRepository sheets, net.officefloor.hq.app.grade.GradeRepository grades, PersonRepository people, ClaimRepository claims, PeriodRepository periods,
            Audit audit, Rollup rollup, net.officefloor.hq.app.setting.SettingRepository settings, ObjectResponse<QuickAddResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        LocalDate entryDate = settings.entryDate(id, today);
        String newGrade = grades.defaultFor(id, settings.defaultGrade(id));
        String name = PersonFields.name(new PersonRequest(by, request == null ? null : request.name(), newGrade, null, null, null, null));
        ClaimRequest claim = new ClaimRequest(by, null, request == null ? null : request.amount(), "", "");
        BigDecimal amount = ClaimFields.amount(claim);
        // A quick add names no claim it corrects, so it cannot add a correction (a negative amount).
        if (amount.signum() < 0)
            throw new InvalidSheetException("A negative amount is a correction: add it on the person's claim form.");
        LocalDate date = ClaimFields.date(claim, entryDate);
        String note = ClaimFields.note(claim);
        PersonResponse person = people.findByName(id, name);
        LocalDate dueBy = person == null ? claims.dueByForGrade(id, newGrade, date) : claims.dueByFor(id, person.id(), date);
        periods.requireOpen(id, dueBy);

        boolean added = person == null;
        if (added) PersonFields.unique(people, id, name, null);
        if (added) grades.requireChoosable(id, newGrade);
        if (!added) people.requireNotRetiredOn(id, person.id(), date);
        if (added) {
            Rollup.Snapshot figuresBefore = rollup.snapshot(id);
            long personId = people.add(id, name, newGrade, null, null);
            audit.record("PERSON_ADDED sheet=" + id + " by=" + by + " name=" + name + " grade=" + newGrade);
            rollup.report(id, by, figuresBefore);
            person = new PersonResponse(personId, name, newGrade, 1);
        }

        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        long claimId = claims.add(id, person.id(), amount, date, note);
        audit.record("CLAIM_ADDED sheet=" + id + " by=" + by + " person=" + person.name()
                + " amount=" + amount.toPlainString() + " date=" + date);
        if (periods.softClosedOn(id, dueBy)) {
            claims.markLateEntry(id, claimId);
            audit.record("LATE_ENTRY sheet=" + id + " by=" + by + " person=" + person.name()
                    + " amount=" + amount.toPlainString() + " date=" + date);
        }
        rollup.report(id, by, figuresBefore);
        claims.log(id, claimId, "DRAFT", by, today, rollup.dueText(id, claimId));
        ClaimResponse saved = claims.find(id, claimId);
        response.send(new QuickAddResponse(person, added, saved != null ? saved :
                new ClaimResponse(claimId, person.id(), amount.toPlainString(), date.toString(), note, "DRAFT", null, null, null, (String) null)));
    }
}

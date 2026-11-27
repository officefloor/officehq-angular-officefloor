package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Quick-add a DRAFT claim (the amount, dated the entry date, else the sheet's today, an empty note) for the named person, adding the
 * person with the sheet's default grade first when the name is not on the sheet. Every check of the person and claim forms runs
 * before anything is written, so a refusal leaves no new person behind and writes nothing.
 */
public class QuickAdd {
    public void add(@PathVariable("sheetId") String sheetId, @RequestBody QuickAddRequest request,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        String name = People.name(new PersonRequest(request == null ? null : request.name(), "A", null, null, null, null, null, null));
        ClaimRequest claim = new ClaimRequest(request == null ? null : request.amount(), "", "", "", null, null);
        BigDecimal amount = Claims.amount(claim);
        String note = Claims.note(claim);
        if (amount.signum() < 0) {
            throw new InvalidSheetException("A correction must name the settled claim it corrects.");
        }
        store.ensure(id);
        String grade = store.defaultGrade(id);
        LocalDate date = Claims.date(claim, store.claimDefaultDate(id));
        synchronized (store) {
            Long pid = store.personIdByName(id, name);
            // the due-by the claim would be fixed with: a new person has the default grade and no terms of their own
            store.checkOpenPeriod(id, pid != null ? store.dueByFor(id, pid, date)
                    : store.businessDays(id, date, store.termsFor(id, grade, store.today(id))));
            if (pid == null) {
                store.checkGradeForNewPerson(id, grade);
                Rollup before = Rollup.of(id, store);
                store.addPerson(id, name, grade, null, null);
                pid = store.personIdByName(id, name);
                audit.record(AuditLines.line("PERSON_ADDED", id, user, "name=" + name, "grade=" + grade));
                Rollup.record(before, id, user, store, audit);
            }
            if (pid != null) {
                store.checkNotRetired(id, pid, date);
            }
            Rollup before = Rollup.of(id, store);
            if (pid == null || !store.addClaim(id, pid, amount, date, note, null, user == null ? null : user.trim())) {
                throw new InvalidSheetException("No such person on this sheet.");
            }
            audit.record(AuditLines.line("CLAIM_ADDED", id, user, "person=" + store.personName(id, pid),
                    "amount=" + amount.toPlainString(), "date=" + date));
            Claims.lateEntry(id, user, store, audit, pid, store.personName(id, pid), amount, date);
            sheet.set(Rollup.record(before, id, user, store, audit));
        }
    }
}

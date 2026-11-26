package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.web.HttpHeaderParameter;

/**
 * Adds a DRAFT claim of the validated amount, dated the entry date while set (else the sheet's today) with an empty note, to the person of the sheet
 * with the given name (ignoring case), first adding that person with the sheet's default grade (A unless set) when the sheet has none. One change:
 * every check is made before anything is stored, and the audit is written only once all of it is stored.
 */
public class BuildQuickAdd {
    public void build(@PathVariable("sheetId") String sheetId, @Val ValidQuickAdd quickAdd,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, InvalidPersonException, ClosedPeriodException, InvalidClaimException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id); // two quick-adds of one new name at once add the person once
        Sheet before = repository.find(id);
        LocalDate today = repository.claimDefaultDate(id); // the entry date while set
        String grade = repository.defaultGradeForNew(id); // a new person gets the sheet's default grade (A when it is retired)
        Long pid = repository.personIdByName(id, quickAdd.name());
        if (pid == null && repository.nameInTree(id, quickAdd.name(), null)) {
            throw new InvalidPersonException("That name or alias is already in use on a sheet of this sheet's tree");
        }
        // the claim's period is the one containing the due-by it would be fixed with (a new person: of the grade given)
        repository.checkOpenPeriod(id, pid != null ? repository.dueByFor(id, pid, today)
                : repository.dueByForGrade(id, grade, today));
        Sheet mid = before;
        boolean added = pid == null;
        if (added) {
            try {
                repository.addPerson(id, quickAdd.name(), grade, null);
            } catch (DuplicateKeyException e) {
                throw new InvalidPersonException("That name is already in use on this sheet");
            }
            pid = repository.personIdByName(id, quickAdd.name());
            mid = repository.find(id);
        }
        repository.checkNotRetired(id, pid, today);
        long cid = repository.addClaim(id, pid, quickAdd.amount(), today, "");
        repository.logClaimStatus(id, cid, user);
        String name = repository.personName(id, pid);
        Sheet after = repository.find(id);
        if (added) {
            audit.personAdded(id, user, name, grade, null, null);
            audit.rollup(id, user, before, mid);
        }
        audit.claimAdded(id, user, name, quickAdd.amount(), today);
        if (repository.lateEntry(id, cid)) {
            audit.lateEntry(id, user, name, quickAdd.amount(), today);
        }
        audit.rollup(id, user, mid, after);
        sheet.set(after);
    }
}

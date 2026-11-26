package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.web.HttpHeaderParameter;

/** Adds the validated claim to a person of the sheet (a blank date takes the entry date while set, else the sheet's today) and publishes the sheet. */
public class BuildClaim {
    public void build(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ValidClaim claim, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, PersonNotFoundException, ClosedPeriodException, InvalidClaimException {
        String id = SheetIds.valid(sheetId);
        Sheet before = repository.find(id);
        long pid = Ids.parse(personId);
        LocalDate today = repository.today(id);
        if (today == null || pid < 0 || !repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        LocalDate date = claim.date() == null ? repository.claimDefaultDate(id) : claim.date();
        repository.checkOpenPeriod(id, repository.dueByFor(id, pid, date));
        repository.checkNotRetired(id, pid, date);
        repository.checkCorrects(id, pid, claim.corrects());
        repository.checkCorrectionLimit(id, pid, claim.corrects(), claim.amount(), null);
        repository.checkRef(id, claim.ref(), null);
        long cid = repository.addClaim(id, pid, claim.amount(), date, claim.note(), claim.corrects(), claim.ref());
        repository.setClaimTags(id, cid, claim.tags());
        repository.logClaimStatus(id, cid, user);
        audit.claimAdded(id, user, repository.personName(id, pid), claim.amount(), date, claim.ref(), claim.tags());
        if (repository.lateEntry(id, cid)) {
            audit.lateEntry(id, user, repository.personName(id, pid), claim.amount(), date);
        }
        Sheet after = repository.find(id);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}

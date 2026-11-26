package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.web.HttpHeaderParameter;

/**
 * Adds a DRAFT claim per pasted line, in order, to the person of the sheet with that name (as names are compared).
 * One change: every line is checked (person on the sheet, open period, not retired) before anything is stored, and
 * the audit is written only once all of it is stored.
 */
public class BuildPasteClaims {
    public void build(@PathVariable("sheetId") String sheetId, @Val ValidPaste paste,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<Sheet> sheet) throws InvalidSheetIdException, ClosedPeriodException, InvalidClaimException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        Sheet before = repository.find(id);
        LocalDate today = repository.claimDefaultDate(id); // a blank date takes the entry date while set
        record Planned(long personId, ValidClaim claim, LocalDate date) {
        }
        List<Planned> planned = new ArrayList<>();
        int n = 0;
        for (PastedClaim line : paste.lines()) {
            n++;
            String where = "Line " + n + ": ";
            Long pid = repository.personIdByName(id, line.name());
            if (pid == null) {
                throw new InvalidClaimException(where + "No person named " + line.name() + " on this sheet");
            }
            LocalDate date = line.claim().date() == null ? today : line.claim().date();
            try {
                repository.checkOpenPeriod(id, repository.dueByFor(id, pid, date));
            } catch (ClosedPeriodException e) {
                throw new InvalidClaimException(where + e.getMessage());
            }
            if (line.claim().ref() != null && repository.refInUse(id, line.claim().ref(), null)) {
                throw new InvalidClaimException(where + "The reference " + line.claim().ref()
                        + " is already used on this sheet");
            }
            try {
                repository.checkNotRetired(id, pid, date);
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException(where + e.getMessage());
            }
            planned.add(new Planned(pid, line.claim(), date));
        }
        List<String> names = new ArrayList<>();
        List<Boolean> late = new ArrayList<>();
        for (Planned p : planned) {
            long cid = repository.addClaim(id, p.personId(), p.claim().amount(), p.date(), p.claim().note(), null,
                    p.claim().ref());
            repository.logClaimStatus(id, cid, user);
            names.add(repository.personName(id, p.personId()));
            late.add(repository.lateEntry(id, cid));
        }
        Sheet after = repository.find(id);
        for (int i = 0; i < planned.size(); i++) {
            audit.claimAdded(id, user, names.get(i), planned.get(i).claim().amount(), planned.get(i).date(),
                    planned.get(i).claim().ref());
            if (late.get(i)) {
                audit.lateEntry(id, user, names.get(i), planned.get(i).claim().amount(), planned.get(i).date());
            }
        }
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}

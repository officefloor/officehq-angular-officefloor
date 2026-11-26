package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Holds each selected person of the sheet from the from-date (blank: the sheet's today) to the optional to-date, in
 * list order, exactly as the row's hold would: the same PERSON_HELD and rollup records are written for each. Refused,
 * changing nothing, when the to-date is before the from-date, when a selected person is not on the sheet, or when the
 * sheet is archived. A viewer holds no one (0 held, nothing written).
 */
public class ApplyBulkHold {
    public void apply(@PathVariable("sheetId") String sheetId, @Val BulkHoldRequest request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<BulkHoldResult> result)
            throws InvalidSheetIdException, PersonNotFoundException, SheetArchivedException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        Sheet sheet = repository.find(id);
        if (sheet != null && repository.isViewer(id, user)) {
            result.set(new BulkHoldResult(sheet, 0)); // a viewer changes nothing
            return;
        }
        if (sheet != null && sheet.archived()) {
            throw new SheetArchivedException();
        }
        LocalDate today = repository.today(id);
        if (today == null) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        Set<Long> selected = new LinkedHashSet<>(request.personIds());
        Set<Long> listed = new LinkedHashSet<>();
        if (sheet != null) {
            for (Person p : sheet.people()) {
                if (selected.contains(p.id())) {
                    listed.add(p.id());
                }
            }
        }
        for (long pid : selected) {
            if (pid < 0 || (!listed.contains(pid) && !repository.personExists(id, pid))) {
                throw new PersonNotFoundException("No such person on this sheet");
            }
            listed.add(pid); // on the sheet but not listed: after those listed
        }
        LocalDate from = request.from().isEmpty() ? today : LocalDate.parse(request.from());
        LocalDate to = request.to().isEmpty() ? null : LocalDate.parse(request.to());
        if (to != null && to.isBefore(from)) {
            throw new InvalidPersonException("A hold's to-date cannot be before its from-date");
        }
        int held = 0;
        for (long pid : listed) {
            repository.lockPerson(id, pid);
            Sheet before = repository.find(id);
            repository.addHold(id, pid, from, to);
            audit.personHeld(id, user, repository.personName(id, pid), from);
            Sheet after = repository.find(id);
            audit.rollup(id, user, before, after);
            held++;
        }
        result.set(new BulkHoldResult(repository.find(id), held));
    }
}

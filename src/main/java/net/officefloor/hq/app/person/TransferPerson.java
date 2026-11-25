package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/people/{personId}/transfer: a steward moves a person (not retired) to
 *  another sheet by id, with their grades, terms, contact, aliases and claims; gets back the person as
 *  they now stand on the other sheet. When someone there already has the person's name or one of
 *  their aliases (as names are compared), the person is merged into them on arrival, as a merge does. */
public class TransferPerson {
    public void transfer(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody TransferRequest request, SheetStore sheets, PersonStore store, ClaimStore claims,
            PeriodStore periods, Audit audit, SettingsStore roles, Rollup rollup, ObjectResponse<Person> response)
            throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String to = request == null || request.to() == null ? "" : request.to().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (roles.viewer(sheet, user)) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        if (!Role.STEWARD.equals(roles.role(sheet, user)))
            throw new InvalidPersonException("Only a steward can transfer people.");
        if (sheets.today(sheet) == null) throw new InvalidPersonException("Load the sheet first.");
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        Person person = store.find(sheet, id);
        if (person == null) throw new InvalidPersonException("No such person on this sheet.");
        if (person.retiredFrom() != null) throw new InvalidPersonException("A retired person cannot be transferred.");
        if (to.isEmpty()) throw new InvalidPersonException("Enter the id of the sheet to transfer to.");
        if (to.equals(sheet)) throw new InvalidPersonException("Choose another sheet than this one.");
        // a sheet id never used starts an empty sheet, as loading it would
        sheets.open(to, user);
        if (roles.archived(to)) throw new InvalidPersonException("The other sheet is archived; nothing on it can change.");
        // arriving where someone already goes by the name or an alias, the person is merged into them
        List<Long> matches = store.transferMatches(to, person);
        Person into = null;
        if (matches.size() > 1)
            throw new InvalidPersonException("The person's names match more than one person on the other sheet.");
        if (matches.size() == 1) {
            into = store.find(to, matches.get(0));
            if (into.retiredFrom() != null)
                throw new InvalidPersonException("The person would merge into a retired person on the other sheet.");
        } else {
            String conflict = store.transferConflict(to, person);
            if (conflict != null) throw new InvalidPersonException(conflict);
        }

        Rollup.Snapshot beforeHere = rollup.snapshot(sheet);
        Rollup.Snapshot beforeThere = rollup.snapshot(to);
        PersonStore.Transferred moved = store.transfer(sheet, id, to, user, into == null ? null : into.id());
        boolean byPeriod = roles.periodNumberingOn(to);
        Map<String, String> numbers = new HashMap<>();
        for (int i = 0; i < moved.toNumber().size(); i++) {
            long claimId = moved.toNumber().get(i);
            String sequence = null;
            if (byPeriod) {
                Claim c = claims.find(to, claimId);
                String period = periods.nameOn(to, LocalDate.parse(c.dueBy()));
                sequence = period == null ? "" : period;
            }
            numbers.put(moved.oldNumbers().get(i), claims.number(to, claimId, sequence));
        }
        store.renumberLinks(to, moved, numbers);

        audit.change("PERSON_TRANSFERRED", sheet, user, "name=" + person.name(), "to=" + to);
        rollup.audit(sheet, user, beforeHere);
        audit.change("PERSON_TRANSFERRED", to, user, "name=" + person.name(), "from=" + sheet);
        if (into != null) audit.change("PERSON_MERGED", to, user, "from=" + person.name(), "into=" + into.name());
        rollup.audit(to, user, beforeThere);
        response.send(store.find(to, moved.id()));
    }
}

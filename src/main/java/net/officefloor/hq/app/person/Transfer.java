package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;

/** Moving a person from one sheet to another by the transfer rules, writing the transfer's audit lines.
 *  Shared by a transfer and by undoing one. */
final class Transfer {
    private Transfer() {
    }

    /** The person's id on the other sheet, and this sheet's figures before the move. */
    record Result(long id, Rollup.Snapshot beforeHere) {
    }

    static Result move(String sheet, Person person, String to, String user, SheetStore sheets, PersonStore store,
            ClaimStore claims, PeriodStore periods, Audit audit, SettingsStore roles, Rollup rollup)
            throws InvalidPersonException {
        if (person.retiredFrom() != null) throw new InvalidPersonException("A retired person cannot be transferred.");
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
        PersonStore.Transferred moved = store.transfer(sheet, person.id(), to, user, into == null ? null : into.id());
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
        if (into == null) store.arrivedOn(to, moved.id(), sheets.today(to));

        audit.change("PERSON_TRANSFERRED", sheet, user, "name=" + person.name(), "to=" + to);
        rollup.audit(sheet, user, beforeHere);
        audit.change("PERSON_TRANSFERRED", to, user, "name=" + person.name(), "from=" + sheet);
        if (into != null) audit.change("PERSON_MERGED", to, user, "from=" + person.name(), "into=" + into.name());
        rollup.audit(to, user, beforeThere);
        return new Result(moved.id(), beforeHere);
    }
}

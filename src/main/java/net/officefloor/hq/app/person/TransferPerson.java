package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.claim.ClaimNumbers;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * A steward transfers a person to another sheet by id (see {@link PersonRepository#transfer}): not a
 * retired person, not to this sheet itself, and not when their contact is already on the other sheet
 * (but for the person they merge into). When a person on the other sheet has their name or an alias (as
 * names are compared), the arriving person is merged into them exactly as a merge does (claims after
 * theirs, aliases joined, bound figures kept, statement counts added) and the other sheet audits PERSON_MERGED after
 * PERSON_TRANSFERRED; refused when the names match more than one person there, or that person is retired. Each claim that had a number takes the other sheet's next one, in the
 * order the claims were opened (the sheet's today when each was first opened, then the order they were
 * added). This sheet audits PERSON_TRANSFERRED to=, the other PERSON_TRANSFERRED from=, each followed by
 * its own figures. A refused transfer writes nothing. Responds with the person as they arrived.
 */
public class TransferPerson {
    public void transfer(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody TransferRequest request, SheetRepository sheets, PersonRepository people,
            ClaimRepository claims, PeriodRepository periods, Audit audit, Rollup rollup,
            SettingRepository settings, ObjectResponse<PersonResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        response.send(run(id, by, personId, request == null ? null : request.to(), sheets, people, claims, periods,
                audit, rollup, settings));
    }

    /** Transfer the person by exactly the rules above (refused: nothing written); the person as they arrived. */
    static PersonResponse run(String id, String by, String personId, String toSheet, SheetRepository sheets,
            PersonRepository people, ClaimRepository claims, PeriodRepository periods, Audit audit, Rollup rollup,
            SettingRepository settings) throws InvalidSheetException {
        settings.refuseViewer(id, by);
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        if (!"steward".equals(settings.role(id, by)))
            throw new InvalidSheetException("Only a steward can transfer people.");
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        PersonResponse person = people.find(id, pid);
        if (person == null) throw new InvalidSheetException("No such person.");
        String raw = toSheet == null ? "" : toSheet.trim();
        if (raw.isEmpty()) throw new InvalidSheetException("Enter the sheet id to transfer to.");
        String to = SheetIds.id(raw);
        if (to.equals(id)) throw new InvalidSheetException("A person cannot be transferred to their own sheet.");
        if (person.retiredFrom() != null)
            throw new InvalidSheetException(person.name() + " is retired and cannot be transferred.");
        settings.refuseViewer(to, by);
        // A person on the other sheet with the arriving name or an alias (as names are compared) is merged into.
        PersonResponse into = null;
        {
            java.util.List<String> names = new java.util.ArrayList<>();
            names.add(person.name());
            names.addAll(person.aliases());
            for (String n : names) {
                PersonResponse match = people.findByName(to, n);
                if (match == null) continue;
                if (into != null && into.id() != match.id())
                    throw new InvalidSheetException("The names of " + person.name() + " match more than one person on sheet "
                            + to + ".");
                into = match;
            }
        }
        if (into != null && into.retiredFrom() != null)
            throw new InvalidSheetException(into.name() + " on sheet " + to + " is retired; no one can be merged into them.");
        {
            java.util.Set<String> used = new java.util.HashSet<>();
            for (String s : people.tree(to)) {
                if (s.equals(id)) continue; // the person leaves this sheet
                for (PersonResponse other : people.list(s)) {
                    used.add(other.name().trim().toLowerCase(java.util.Locale.ROOT));
                    for (String a : other.aliases()) used.add(a.trim().toLowerCase(java.util.Locale.ROOT));
                }
            }
            java.util.List<String> names = new java.util.ArrayList<>();
            names.add(person.name());
            names.addAll(person.aliases());
            for (String n : names)
                if (used.contains(n.trim().toLowerCase(java.util.Locale.ROOT)))
                    throw new InvalidSheetException("The name " + n + " is already in use on a sheet of sheet " + to + "'s tree.");
        }
        if (person.contact() != null && people.contactTaken(to, person.contact(), into == null ? null : into.id()))
            throw new InvalidSheetException("The contact " + person.contact() + " is already on sheet " + to + ".");

        sheets.ensure(to, by);
        Rollup.Snapshot sourceBefore = rollup.snapshot(id);
        Rollup.Snapshot targetBefore = rollup.snapshot(to);

        // The claims oldest first (by list place), so the newest stays the newest on the other sheet.
        List<ClaimResponse> moving = new ArrayList<>(claims.ofPerson(id, pid));
        java.util.Collections.reverse(moving);
        PersonRepository.Transferred moved = people.transfer(id, pid, to);
        people.setArrivedOn(to, moved.personId(), sheets.today(to));

        // Numbered claims take the other sheet's next numbers in the order they were opened.
        Map<Long, java.time.LocalDate> openedOn = people.firstOpenedOn(id, pid);
        List<ClaimResponse> numbered = new ArrayList<>();
        for (ClaimResponse c : moving) if (c.number() != null) numbered.add(c);
        numbered.sort(Comparator
                .comparing((ClaimResponse c) -> openedOn.getOrDefault(c.id(), java.time.LocalDate.parse(c.date())))
                .thenComparingLong(ClaimResponse::id));
        Map<String, String> renumbered = new HashMap<>();
        for (ClaimResponse c : numbered) {
            String number = ClaimNumbers.numberFor(to, c, claims, periods, settings);
            claims.setNumber(to, moved.claimIds().get(c.id()), number);
            renumbered.put(c.number(), number);
        }
        // A claim naming another by number (a correction, a split) names it by its new number when it moved too.
        for (ClaimResponse c : moving) {
            long newId = moved.claimIds().get(c.id());
            people.setClaimLinks(to, newId, renumbered.getOrDefault(c.corrects(), c.corrects()),
                    renumbered.getOrDefault(c.splitFrom(), c.splitFrom()));
        }
        people.removeTransferred(id, pid);

        audit.record("PERSON_TRANSFERRED sheet=" + id + " by=" + by + " name=" + person.name() + " to=" + to);
        rollup.report(id, by, sourceBefore);
        if (into != null) people.merge(to, moved.personId(), into.id(), person.name());

        audit.record("PERSON_TRANSFERRED sheet=" + to + " by=" + by + " name=" + person.name() + " from=" + id);
        if (into != null)
            audit.record("PERSON_MERGED sheet=" + to + " by=" + by + " from=" + person.name() + " into=" + into.name());
        rollup.report(to, by, targetBefore);
        return people.find(to, into != null ? into.id() : moved.personId());
    }
}

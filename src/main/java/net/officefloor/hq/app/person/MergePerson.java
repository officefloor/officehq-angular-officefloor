package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Merge the person into another person on the sheet. Only a steward merges; merging a person into
 *  themselves, or when either is retired, is refused.
 *  <ul>
 *  <li>The merged person's claims move to the other (numbers and dates kept), listed after the other's
 *  claims in the order they were added, each keeping any figure a statement bound it to.</li>
 *  <li>The merged person's statements go to the other: the other's statement count becomes their own plus
 *  the merged person's, and the other's last statement stays theirs (or, having none, becomes the merged
 *  person's).</li>
 *  <li>The merged person's name and aliases become aliases of the other.</li>
 *  <li>The merged person's patrons are added to the other's (never the other themselves, no repeats);
 *  anyone naming the merged person as patron names the other instead (no repeats).</li>
 *  <li>The merged person's pool memberships move to the other (shares added when the other is already
 *  a member).</li>
 *  <li>The merged person's figures fixed by a closed (or soft-closed) period, and their opening balances,
 *  are added to the other's.</li>
 *  <li>Their watchers are dropped, and the merged person is hidden (their holds and contact with
 *  them), the merge kept so it can be undone (see {@link UndoMerge}).</li>
 *  </ul> */
public class MergePerson {

    public void merge(@Val MergeInput input, @Val Person person, @Val Sheet sheet, PersonRepository people,
            ClaimRepository claims, PatronRepository patrons, PersonWatchRepository watches,
            StatementRepository statements, SheetRepository sheets,
            net.officefloor.hq.app.period.PeriodRepository periods, SheetRoleRepository roles, PersonMergeRepository merges, HttpServletRequest http,
            Out<Merger> mergerOut) throws InvalidPersonException {
        String role = roles.roleOf(sheet.getId(), Audit.user(http));
        if (!SheetRole.STEWARD.equals(role)) {
            throw new InvalidPersonException("Only a steward may merge people.");
        }
        if (person.getId().equals(input.intoId())) {
            throw new InvalidPersonException(person.getName() + " cannot be merged into themselves.");
        }
        Person into = people.findByIdAndSheetId(input.intoId(), sheet.getId())
                .orElseThrow(() -> new InvalidPersonException("No such person on this sheet."));
        if (person.isRetired() || into.isRetired()) {
            throw new InvalidPersonException("A retired person cannot be merged, nor merged into.");
        }
        Long fromId = person.getId();
        Long intoId = into.getId();
        String sheetId = sheet.getId();

        // Claims: moved in the order they were added, each listed as the other's newest.
        List<Claim> moving = new ArrayList<>(claims.findBySheetIdAndPersonIdOrderByIdDesc(sheetId, fromId));
        moving.sort(Comparator.comparing(Claim::getListed, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Claim::getId));
        List<Long> movedIds = new ArrayList<>();
        for (Claim claim : moving) {
            movedIds.add(claim.getId());
            claim.setPersonId(intoId);
            claims.save(claim);
            claims.relist(claim.getId());
        }

        // Patrons: the merged person's move to the other; those naming the merged person name the other.
        List<Patron> all = patrons.findBySheetIdOrderByIdAsc(sheetId);
        Set<String> kept = new HashSet<>();
        for (Patron p : all) {
            if (!p.getPersonId().equals(fromId) && !p.getPatronId().equals(fromId)) {
                kept.add(p.getPersonId() + ":" + p.getPatronId());
            }
        }
        List<Patron> added = new ArrayList<>();
        for (Patron p : all) {
            Long who = p.getPersonId().equals(fromId) ? intoId : p.getPersonId();
            Long patron = p.getPatronId().equals(fromId) ? intoId : p.getPatronId();
            if (who.equals(p.getPersonId()) && patron.equals(p.getPatronId())) {
                continue; // untouched
            }
            patrons.delete(p);
            if (!who.equals(patron) && kept.add(who + ":" + patron)) {
                added.add(new Patron(sheetId, who, patron));
            }
        }
        patrons.flush();
        patrons.saveAll(added);

        // Pools: memberships move to the other, shares added when already a member.
        sheet.mergePoolMembers(fromId, intoId);
        sheet.mergeCrews(fromId, intoId);
        sheet.mergePlans(fromId, intoId);
        sheets.saveAndFlush(sheet);

        // Periods: the merged person's fixed figures and openings join the other's.
        List<net.officefloor.hq.app.period.Period> sheetPeriods = periods.findBySheetIdOrderByFromAsc(sheetId);
        sheetPeriods.forEach(pd -> pd.mergePerson(fromId, intoId));
        periods.saveAll(sheetPeriods);

        // Statements join the other's; watchers are dropped; holds, grades, aliases and contact go with the person.
        statements.joinInto(sheetId, fromId, sheetId, intoId);
        watches.deleteAll(watches.findByPersonIdOrderByIdAsc(fromId));
        List<String> names = new ArrayList<>();
        names.add(person.getName());
        person.getAliases().forEach(a -> names.add(a.getAlias()));
        List<String> ownAliases = new ArrayList<>(names.subList(1, names.size()));
        String fromName = person.getName();
        person.hideAsMerged(intoId);
        people.save(person);
        people.flush();

        List<String> addedAliases = new ArrayList<>();
        for (String name : names) {
            if (!into.hasAliasKey(Person.nameKey(name))) {
                into.addAlias(name);
                addedAliases.add(name);
            }
        }
        people.save(into);
        merges.save(new PersonMerge(sheetId, fromId, intoId, Audit.user(http), sheet.getToday(), movedIds,
                ownAliases, addedAliases));
        mergerOut.set(new Merger(fromName, into.getName()));
    }
}

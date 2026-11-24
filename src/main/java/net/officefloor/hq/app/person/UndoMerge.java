package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Undo the last merge into the person: only the steward who made it, only on the sheet-today it was
 *  made, and only once. The merged person is back at the end of the list with the claims that came from
 *  them (as they are now) and their own aliases, which leave the other's. Patron, pool, period and
 *  statement changes stay. */
public class UndoMerge {

    public void undo(@Val Person into, @Val Sheet sheet, PersonRepository people, ClaimRepository claims,
            PersonMergeRepository merges, SheetRoleRepository roles, HttpServletRequest http,
            Out<Merger> mergerOut) throws InvalidPersonException {
        String user = Audit.user(http);
        String sheetId = sheet.getId();
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheetId, user))) {
            throw new InvalidPersonException("Only a steward may undo a merge.");
        }
        PersonMerge merge = merges.findFirstBySheetIdAndIntoIdOrderByIdDesc(sheetId, into.getId())
                .filter(m -> !m.isUndone())
                .orElseThrow(() -> new InvalidPersonException(into.getName() + " has no merge to undo."));
        if (!user.equals(merge.getMadeBy())) {
            throw new InvalidPersonException("Only " + merge.getMadeBy() + ", who made the merge, may undo it.");
        }
        if (!merge.getMadeOn().equals(sheet.getToday())) {
            throw new InvalidPersonException("A merge can be undone only on the day it was made ("
                    + merge.getMadeOn() + ").");
        }

        // The merged person's names must be free again once the names added by the merge leave the other.
        Set<String> added = merge.getAddedAliases().stream().map(Person::nameKey).collect(Collectors.toSet());
        List<String> own = merge.getOwnAliases();
        String fromName = merges.nameOf(merge.getFromId());
        if (fromName == null) {
            throw new InvalidPersonException("The merged person is no longer there to restore.");
        }
        for (String name : concat(fromName, own)) {
            Optional<Person> taken = people.findBySheetIdAndNameOrAlias(sheetId, name);
            if (taken.isPresent() && !(taken.get().getId().equals(into.getId()) && added.contains(Person.nameKey(name)))) {
                throw new InvalidPersonException("The name " + name + " is now taken on this sheet.");
            }
        }
        long position = people.nextPosition(sheetId);

        added.forEach(into::removeAliasKey);
        people.save(into);
        people.flush();
        merges.unhide(merge.getFromId());
        Person from = people.findByIdAndSheetId(merge.getFromId(), sheetId).orElseThrow();
        from.restoreFromMerge(own, position);
        people.save(from);

        for (Long claimId : merge.getClaimIds()) {
            Optional<Claim> claim = claims.findById(claimId);
            if (claim.isPresent() && sheetId.equals(claim.get().getSheetId())
                    && into.getId().equals(claim.get().getPersonId())) {
                claim.get().setPersonId(from.getId());
                claims.save(claim.get());
            }
        }
        merge.markUndone();
        merges.save(merge);
        people.flush();
        mergerOut.set(new Merger(from.getName(), into.getName()));
    }

    private static List<String> concat(String first, List<String> rest) {
        List<String> all = new java.util.ArrayList<>();
        all.add(first);
        all.addAll(rest);
        return all;
    }
}

package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimNumbering;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Transfer the person to another sheet by id. Only a steward transfers; a retired person, this
 *  sheet's own id, or a contact of the person already on the other sheet is refused.
 *  <p>When a name or alias of the person (compared as names are) is already someone's name or alias on
 *  the other sheet, the person arrives and is merged into them, as a merge does: their claims are
 *  listed after the other's (numbered on the other sheet as below, bound figures kept), their statements join the other's (the other's last stays theirs, or having none becomes the arriving person's), their name and
 *  aliases join the other's aliases, and they are removed. Matching more than one person, or a retired
 *  one, is refused.
 *  <ul>
 *  <li>The person arrives with their grades (and from-dates), terms, contact and aliases; their holds
 *  are dropped.</li>
 *  <li>Their claims go with them (status, dates, notes, tags, frozen figures and logs kept); each claim
 *  that had a number takes the other sheet's next number, in the order the claims were opened (the
 *  sheet's today when each was opened, then the order they were added). Figures a statement bound are
 *  kept; references are not carried.</li>
 *  <li>Their statements go with them; their patron links, pool memberships and watches are dropped.</li>
 *  </ul> */
public class TransferPerson {

    private static final Pattern OPENED = Pattern.compile("OPEN by .* on (\\d{4}-\\d{2}-\\d{2}) due=.*");

    public void transfer(@Val TransferInput input, @Val Person person, @Val Sheet sheet, PersonRepository people,
            ClaimRepository claims, PatronRepository patrons, PersonWatchRepository watches,
            StatementRepository statements, SheetRepository sheets, SheetRoleRepository roles,
            RateRepository rates, ClaimNumbering numbering, SheetTree tree, HttpServletRequest http, Out<Transfer> transferOut)
            throws InvalidPersonException {
        String role = roles.roleOf(sheet.getId(), Audit.user(http));
        if (!SheetRole.STEWARD.equals(role)) {
            throw new InvalidPersonException("Only a steward may transfer people.");
        }
        if (person.isRetired()) {
            throw new InvalidPersonException("A retired person cannot be transferred.");
        }
        String toId = input.toSheet();
        if (toId.equals(sheet.getId())) {
            throw new InvalidPersonException("A person cannot be transferred to their own sheet.");
        }
        Sheet to = sheets.findById(toId).orElse(null);
        if (to != null && to.isArchived()) {
            throw new InvalidPersonException("Sheet " + toId + " is archived: nothing may be transferred to it.");
        }
        List<String> names = new ArrayList<>();
        names.add(person.getName());
        person.getAliases().forEach(a -> names.add(a.getAlias()));
        // A name or alias already on the other sheet: the arriving person merges into that person.
        Person into = null;
        for (String name : names) {
            Person match = people.findBySheetIdAndNameOrAlias(toId, name).orElse(null);
            if (match != null) {
                if (into != null && !into.getId().equals(match.getId())) {
                    throw new InvalidPersonException(person.getName() + " matches more than one person on sheet "
                            + toId + ".");
                }
                into = match;
            }
            if (to != null && tree.takenInTree(toId, name, sheet.getId())) {
                throw new InvalidPersonException(name + " is already on a sheet of sheet " + toId + "'s tree.");
            }
        }
        if (into != null && into.isRetired()) {
            throw new InvalidPersonException(into.getName() + " on sheet " + toId + " is retired: "
                    + person.getName() + " cannot be merged into them.");
        }
        if (into == null && person.getContact() != null
                && !people.findBySheetIdAndContact(toId, person.getContact()).isEmpty()) {
            throw new InvalidPersonException("The contact " + person.getContact() + " is already on sheet " + toId + ".");
        }
        if (to == null) {
            to = sheets.saveAndFlush(new Sheet(toId, LocalDate.now()));
        }
        RollupSnapshot toBefore = RollupSnapshot.of(to, people, claims, rates, statements);

        String fromId = sheet.getId();
        Long personId = person.getId();

        // Claims: numbered on the other sheet in the order they were opened; bound figures kept, refs lost.
        List<Claim> moving = new ArrayList<>(claims.findBySheetIdAndPersonIdOrderByIdDesc(fromId, personId));
        List<Claim> numbered = new ArrayList<>(moving.stream().filter(c -> c.getNumber() != null).toList());
        numbered.sort(Comparator.comparing(TransferPerson::openedOn).thenComparing(Claim::getId));
        Map<String, String> renumbered = new HashMap<>();
        for (Claim claim : numbered) {
            renumbered.put(claim.getNumber(), numbering.next(to, claim.getDate()));
        }
        for (Claim claim : moving) {
            claim.setSheetId(toId);
            if (claim.getNumber() != null) {
                claim.setNumber(renumbered.get(claim.getNumber()));
            }
            if (claim.getCorrects() != null) {
                claim.setCorrects(renumbered.get(claim.getCorrects()));
            }
            if (claim.getSplitFrom() != null) {
                claim.setSplitFrom(renumbered.get(claim.getSplitFrom()));
            }
            claim.setRef(null);
            claim.setBatch(null);
            claim.setLockedBy(null);
            to.useTags(claim.getTags());
            claims.save(claim);
        }

        if (into != null) {
            // Merged into the person already there: claims listed after theirs, in the order added.
            Long intoId = into.getId();
            moving.sort(Comparator.comparing(Claim::getListed, Comparator.nullsFirst(Comparator.naturalOrder()))
                    .thenComparing(Claim::getId));
            for (Claim claim : moving) {
                claim.setPersonId(intoId);
                claims.save(claim);
                claims.relist(claim.getId());
            }
        } else {
            // arriving as themselves, the person's tags come with them
            to.useTags(person.getTags());
        }

        // The person leaves this sheet entirely.
        patrons.deleteAll(patrons.findBySheetIdOrderByIdAsc(fromId).stream()
                .filter(p -> p.getPersonId().equals(personId) || p.getPatronId().equals(personId)).toList());
        sheet.removePoolMembers(personId);
        sheet.removeCrewMembers(personId);
        sheets.save(sheet);
        statements.joinInto(fromId, personId, toId, into != null ? into.getId() : personId);
        watches.deleteAll(watches.findByPersonIdOrderByIdAsc(personId));
        String name = person.getName();
        if (into != null) {
            // The arriving person's name and aliases are joined to the other's aliases; they are removed.
            people.delete(person);
            people.flush();
            Set<String> have = new HashSet<>();
            have.add(into.getName());
            into.getAliases().forEach(a -> have.add(a.getAlias()));
            for (String alias : names) {
                if (have.add(alias.trim())) {
                    into.addAlias(alias);
                }
            }
            people.save(into);
            sheets.save(to);
            transferOut.set(new Transfer(name, to, toBefore, into.getName()));
            return;
        }
        person.transferTo(toId, to.getToday());
        person.setPosition(people.nextPosition(toId));
        people.save(person);
        sheets.save(to);
        transferOut.set(new Transfer(name, to, toBefore, null));
    }

    /** The sheet's today on which the claim was first opened (from its status log), else its date. */
    private static LocalDate openedOn(Claim claim) {
        for (String line : claim.getStatusLog()) {
            Matcher m = OPENED.matcher(line);
            if (m.matches()) {
                return LocalDate.parse(m.group(1));
            }
        }
        return claim.getDate();
    }
}

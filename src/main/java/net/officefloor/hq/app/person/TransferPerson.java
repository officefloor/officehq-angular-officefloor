package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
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
 *  sheet's own id, or a name, alias or contact of the person already on the other sheet is refused.
 *  <ul>
 *  <li>The person arrives with their grades (and from-dates), terms, contact and aliases; their holds
 *  are dropped.</li>
 *  <li>Their claims go with them (status, dates, notes, tags, frozen figures and logs kept); each claim
 *  that had a number takes the other sheet's next number, in the order the claims were opened (the
 *  sheet's today when each was opened, then the order they were added). Figures a statement bound are
 *  lost; references are not carried.</li>
 *  <li>Their statements, patron links, pool memberships and watches are dropped.</li>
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
        for (String name : names) {
            if (people.nameOrAliasTaken(toId, name)) {
                throw new InvalidPersonException(name + " is already on sheet " + toId + ".");
            }
            if (to != null && tree.takenInTree(toId, name, sheet.getId())) {
                throw new InvalidPersonException(name + " is already on a sheet of sheet " + toId + "'s tree.");
            }
        }
        if (person.getContact() != null && !people.findBySheetIdAndContact(toId, person.getContact()).isEmpty()) {
            throw new InvalidPersonException("The contact " + person.getContact() + " is already on sheet " + toId + ".");
        }
        if (to == null) {
            to = sheets.saveAndFlush(new Sheet(toId, LocalDate.now()));
        }
        RollupSnapshot toBefore = RollupSnapshot.of(to, people, claims, rates, statements);

        String fromId = sheet.getId();
        Long personId = person.getId();

        // Claims: numbered on the other sheet in the order they were opened; bound figures and refs lost.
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
            claim.unbind();
            claim.setRef(null);
            claim.setBatch(null);
            claim.setLockedBy(null);
            to.useTags(claim.getTags());
            claims.save(claim);
        }

        // The person leaves this sheet entirely.
        patrons.deleteAll(patrons.findBySheetIdOrderByIdAsc(fromId).stream()
                .filter(p -> p.getPersonId().equals(personId) || p.getPatronId().equals(personId)).toList());
        sheet.removePoolMembers(personId);
        sheets.save(sheet);
        statements.deleteAll(statements.findBySheetIdOrderByIdAsc(fromId).stream()
                .filter(s -> s.getPersonId().equals(personId)).toList());
        watches.deleteAll(watches.findByPersonIdOrderByIdAsc(personId));
        person.transferTo(toId);
        person.setPosition(people.nextPosition(toId));
        people.save(person);
        sheets.save(to);
        transferOut.set(new Transfer(person.getName(), to, toBefore));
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

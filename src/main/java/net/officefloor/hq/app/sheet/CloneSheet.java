package net.officefloor.hq.app.sheet;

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
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Patron;
import net.officefloor.hq.app.person.PatronRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rate.RateVersion;
import net.officefloor.hq.app.rate.RateVersionRepository;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Val;

/** Clone the sheet to another, empty (never used) sheet. Only a steward clones.
 *  <ul>
 *  <li>The clone gets this sheet's today, settings, roles, rates, holidays, void reasons, templates,
 *  pools and periods (all open).</li>
 *  <li>It gets the people (grades, terms, contacts, aliases, tags, holds, retirements, patrons, pool
 *  memberships) in their list order.</li>
 *  <li>It gets the claims (status, frozen figures, dates, notes, logs), each person's listed in the
 *  same order; each claim that had a number takes the clone's next number, in the order the claims
 *  were opened (the sheet's today when each was opened, then the order they were added to the clone:
 *  people in list order, each person's claims oldest first). Statements are not copied, so no figure
 *  is bound.</li>
 *  </ul>
 *  Records SHEET_CLONE_MADE to= on this sheet, and on the clone SHEET_CLONED from= followed by a
 *  ROLLUP line for every person and its TOTALS. */
public class CloneSheet {

    private static final Pattern OPENED = Pattern.compile("OPEN by .* on (\\d{4}-\\d{2}-\\d{2}) due=.*");

    public void cloneSheet(@Val CloneInput input, @Val Sheet sheet, SheetRepository sheets, SheetRoleRepository roles,
            PersonRepository people, ClaimRepository claims, PatronRepository patrons, RateRepository rates,
            RateVersionRepository rateVersions,
            PeriodRepository periods, StatementRepository statements, ClaimNumbering numbering, Audit audit,
            HttpServletRequest http) throws CloneRefusedException {
        String user = Audit.user(http);
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), user))) {
            throw new CloneRefusedException("Only a steward may clone the sheet.");
        }
        String toId = input.toSheet();
        if (toId.equals(sheet.getId()) || sheets.existsById(toId)) {
            throw new CloneRefusedException("Sheet " + toId + " is not empty: a sheet may only be cloned to a new one.");
        }
        String fromId = sheet.getId();

        // The sheet itself, its roles, rates and periods (all open).
        Sheet to = sheets.saveAndFlush(sheet.cloneAs(toId));
        for (SheetRole role : roles.findBySheetIdOrderByUserAsc(fromId)) {
            roles.save(new SheetRole(toId, role.getUser(), role.getRole()));
        }
        for (Rate rate : rates.findBySheetId(fromId)) {
            Rate copy = new Rate(toId, rate.getGrade(), rate.getFrom(), rate.getPct());
            copy.setTo(rate.getTo());
            copy.setVersion(rate.getVersion());
            copy.setForwardAfter(rate.getForwardAfter());
            copy = rates.save(copy);
            for (RateVersion older : rateVersions.findByRateIdOrderByVersionAsc(rate.getId())) {
                rateVersions.save(new RateVersion(copy.getId(), older.getVersion(), older.getPct(), older.getTo()));
            }
        }
        for (Period period : periods.findBySheetIdOrderByFromAsc(fromId)) {
            periods.save(new Period(toId, period.getName(), period.getFrom(), period.getTo(), period.getCap()));
        }
        periods.flush();

        // The people, in list order, with their patrons and pool memberships.
        List<Person> originals = people.findBySheetIdOrderByPositionAscIdAsc(fromId);
        Map<Long, Long> personIds = new HashMap<>();
        Map<Long, Integer> personOrder = new HashMap<>();
        for (Person person : originals) {
            Person copy = people.save(person.cloneTo(toId));
            personIds.put(person.getId(), copy.getId());
            personOrder.put(person.getId(), personOrder.size());
        }
        for (Patron patron : patrons.findBySheetIdOrderByIdAsc(fromId)) {
            Long personId = personIds.get(patron.getPersonId());
            Long patronId = personIds.get(patron.getPatronId());
            if (personId != null && patronId != null) {
                patrons.save(new Patron(toId, personId, patronId));
            }
        }
        to.copyPoolMembersFrom(sheet, personIds);

        // The claims: each person's in the order listed (oldest listed first, so the clone lists them alike).
        List<Claim> listed = new ArrayList<>(claims.findBySheetIdOrderByListedDescIdDesc(fromId));
        java.util.Collections.reverse(listed);
        listed.removeIf(c -> !personIds.containsKey(c.getPersonId()));
        // Numbered afresh in the order opened, then in the order added to the clone.
        List<Claim> added = new ArrayList<>(listed);
        added.sort(Comparator.comparing((Claim c) -> personOrder.get(c.getPersonId())));
        List<Claim> numbered = new ArrayList<>(added.stream().filter(c -> c.getNumber() != null).toList());
        numbered.sort(Comparator.comparing(CloneSheet::openedOn)); // stable: ties keep the order added
        Map<String, String> renumbered = new HashMap<>();
        for (Claim claim : numbered) {
            renumbered.put(claim.getNumber(), numbering.next(to, claim.getDate()));
        }
        for (Claim claim : listed) {
            Claim copy = claim.cloneTo(toId, personIds.get(claim.getPersonId()));
            if (claim.getNumber() != null) {
                copy.setNumber(renumbered.get(claim.getNumber()));
            }
            if (claim.getCorrects() != null) {
                copy.setCorrects(renumbered.getOrDefault(claim.getCorrects(), claim.getCorrects()));
            }
            if (claim.getSplitFrom() != null) {
                copy.setSplitFrom(renumbered.getOrDefault(claim.getSplitFrom(), claim.getSplitFrom()));
            }
            claims.save(copy);
        }
        sheets.save(to);
        claims.flush();
        sheets.flush(); // a refused write fails here, before anything is audited

        audit.change("SHEET_CLONE_MADE", fromId, user, "to=" + toId);
        audit.change("SHEET_CLONED", toId, user, "from=" + fromId);
        RollupSnapshot after = RollupSnapshot.of(to, people, claims, rates, statements);
        for (RollupSnapshot.Figures figures : after.people().values()) {
            audit.change("ROLLUP", toId, user, "person=" + figures.name(), "claimed=" + figures.claimed(),
                    "due-total=" + figures.dueTotal(), "overdue-total=" + figures.overdueTotal());
        }
        audit.change("TOTALS", toId, user, "claimed-total=" + after.claimedTotal(), "due-total=" + after.dueTotal(),
                "overdue-total=" + after.overdueTotal());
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

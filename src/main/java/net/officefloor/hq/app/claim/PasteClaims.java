package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupLines;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Take each pasted line, in order, for the person it names (by name or alias, matched as names are
 *  compared: trimmed, ignoring case), and leave its claim OPEN. A line whose person, date and note match
 *  one of that person's claims as they stood before the paste (not VOID nor DELETED; never a claim an
 *  earlier line of the paste added) updates that claim: the newest such DRAFT is edited to the line's
 *  amount (CLAIM_EDITED when it changes) and opened; a line whose matches hold no DRAFT is refused.
 *  Any other line adds a claim as the claim form does (CLAIM_ADDED) and opens it. Each claim is opened
 *  by the signed-in user exactly as the open button would (numbered in paste order, CLAIM_OPENED), each
 *  line followed by the ROLLUP and TOTALS lines it moved. Any refusal (of the add, the edit or the open)
 *  refuses the whole paste: nothing is written. */
public class PasteClaims {

    public void paste(@Val PastedClaims pasted, @Val Sheet sheet, PersonRepository people, ClaimRepository claims,
            PeriodRepository periods, RateRepository rates, StatementRepository statements, Audit audit,
            HttpServletRequest http, Out<PasteClaimsResult> resultOut, SheetRoleRepository roles,
            ClaimNumbering numbering) throws InvalidClaimException {
        String user = Audit.user(http);

        // the claims as they stood before the paste (newest first), with the status each had then
        List<Claim> existing = claims.findBySheetIdOrderByListedDescIdDesc(sheet.getId());
        Map<Long, ClaimStatus> statusBefore = new HashMap<>();
        for (Claim c : existing) {
            statusBefore.put(c.getId(), c.getStatus());
        }

        // check every line's person and match before anything is written
        List<Person> persons = new ArrayList<>();
        List<Claim> matched = new ArrayList<>();
        for (PastedClaim line : pasted.lines()) {
            Person person = people.findBySheetIdAndNameOrAlias(sheet.getId(), line.name())
                    .orElseThrow(() -> new InvalidClaimException(
                            "Line " + line.line() + ": " + line.name() + " is not on this sheet."));
            persons.add(person);
            matched.add(match(line, person, sheet, existing, statusBefore));
        }

        Set<String> refs = new HashSet<>();
        for (int i = 0; i < persons.size(); i++) {
            PastedClaim line = pasted.lines().get(i);
            String ref = line.input().ref();
            if (ref == null) {
                continue;
            }
            Claim target = matched.get(i);
            try {
                ClaimRefs.refuseIfUsed(claims, sheet.getId(), ref, target == null ? null : target.getId());
                if (!refs.add(ClaimRefs.key(ref))) {
                    throw new InvalidClaimException(ClaimRefs.usedMessage(ref));
                }
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException("Line " + line.line() + ": " + e.getMessage());
            }
        }

        for (int i = 0; i < persons.size(); i++) {
            PastedClaim line = pasted.lines().get(i);
            Person person = persons.get(i);
            ClaimInput input = line.input();
            try {
                RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
                Claim claim = matched.get(i) == null
                        ? add(input, person, sheet, claims, periods, rates, audit, user)
                        : edit(matched.get(i), input, person, sheet, claims, periods, audit, user);
                ClaimNumber number = ApplyClaimAction.change(ClaimAction.OPEN, claim, sheet, claims, people, rates,
                        user, periods, roles, numbering);
                claims.flush();
                AuditClaimAction.record(ClaimAction.OPEN, claim, number, new ClaimReason(""), sheet, people, audit,
                        user);
                RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit,
                        user);
            } catch (InvalidClaimException e) {
                // the whole paste is refused: the transaction is rolled back and no audit line is written
                throw new InvalidClaimException("Line " + line.line() + ": " + e.getMessage());
            }
        }
        resultOut.set(new PasteClaimsResult(persons.size()));
    }

    /** The newest DRAFT of the person's claims as they stood before the paste whose date and note are the
     *  line's (null: none match, the line adds a claim); refused when the matches hold no DRAFT. */
    private static Claim match(PastedClaim line, Person person, Sheet sheet, List<Claim> existing,
            Map<Long, ClaimStatus> statusBefore) throws InvalidClaimException {
        LocalDate date = line.input().dateOn(sheet);
        String note = noteOf(line.input().note());
        boolean any = false;
        for (Claim c : existing) {
            ClaimStatus status = statusBefore.get(c.getId());
            if (!Objects.equals(c.getPersonId(), person.getId()) || status == ClaimStatus.VOID
                    || status == ClaimStatus.DELETED || !date.equals(c.getDate())
                    || !note.equals(noteOf(c.getNote()))) {
                continue;
            }
            if (status == ClaimStatus.DRAFT) {
                return c;
            }
            any = true;
        }
        if (any) {
            throw new InvalidClaimException("Line " + line.line() + ": " + person.getName()
                    + "'s claim of " + date + " with that note is not a draft, so it cannot be updated.");
        }
        return null;
    }

    private static String noteOf(String note) {
        return note == null ? "" : note.trim();
    }

    /** Add a DRAFT claim as the claim form does, writing CLAIM_ADDED (and LATE_ENTRY when it is one). */
    private static Claim add(ClaimInput input, Person person, Sheet sheet, ClaimRepository claims,
            PeriodRepository periods, RateRepository rates, Audit audit, String user) throws InvalidClaimException {
        LocalDate date = input.dateOn(sheet);
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "added", ClosedPeriods.dueByFor(person, sheet, date));
        RetiredPeople.refuseIfAfterRetirement(person, date);
        Corrections.refuseIfNotCorrecting(claims, sheet.getId(), person.getId(), input);
        Corrections.refuseIfOverRemaining(claims, sheet.getId(), person.getId(), input, null);
        Claim claim = new Claim(sheet.getId(), person.getId(), input.amount(), date, input.note(), input.corrects());
        claim.setRef(input.ref());
        claim.setDueBy(ClosedPeriods.dueByFor(person, sheet, date));
        claim.setDueTerms(ClosedPeriods.termsFor(person, sheet, date));
        claim.setLateEntry(ClosedPeriods.isLateEntry(periods, sheet.getId(), claim.getDueBy()));
        claim.setCorrectsDate(Corrections.correctedDate(claims, sheet.getId(), person.getId(), input));
        ClaimLog.record(claim, sheet, person, rates, user);
        claims.save(claim);
        claims.flush(); // each claim takes its place in the list in the order pasted
        String amount = "amount=" + input.amount().setScale(2).toPlainString();
        audit.change("CLAIM_ADDED", sheet.getId(), user, "person=" + person.getName(), amount,
                "date=" + date + (input.ref() == null ? "" : " ref=" + input.ref()));
        if (claim.isLateEntry()) {
            audit.change("LATE_ENTRY", sheet.getId(), user, "person=" + person.getName(), amount, "date=" + date);
        }
        return claim;
    }

    /** Edit the matched DRAFT to the line's amount as the claim form would, writing CLAIM_EDITED when the
     *  amount changes. */
    private static Claim edit(Claim claim, ClaimInput input, Person person, Sheet sheet, ClaimRepository claims,
            PeriodRepository periods, Audit audit, String user) throws InvalidClaimException {
        if (claim.getStatus() != ClaimStatus.DRAFT) {
            throw new InvalidClaimException("Only a draft claim can be edited; void it and add a new one.");
        }
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "edited", ClaimResponse.dueBy(claim, sheet));
        if (claim.isLockedByOther(user)) {
            throw new InvalidClaimException("The claim is being edited by " + claim.getLockedBy() + ".");
        }
        boolean changes = input.amount().compareTo(claim.getAmount()) != 0;
        if (claim.hasLines() && changes) {
            throw new InvalidClaimException("The claim's amount is the sum of its lines; it cannot be typed.");
        }
        if (input.ref() != null) {
            claim.setRef(input.ref());
        }
        if (changes) {
            claim.setAmount(input.amount());
            claim.setEditedBy(user);
        }
        claims.save(claim);
        claims.flush();
        if (changes) {
            audit.change("CLAIM_EDITED", sheet.getId(), user, "person=" + person.getName(),
                    "amount=" + claim.getAmount().setScale(2).toPlainString(), "date=" + claim.getDate());
        }
        return claim;
    }
}

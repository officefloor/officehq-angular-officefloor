package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupLines;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Add a DRAFT claim per pasted line, in order, for the person it names (by name or alias, matched as
 *  names are compared: trimmed, ignoring case). Every line is first checked as the claim form checks an add (the
 *  person must be on the sheet, the date not in a closed period nor after the person's retirement);
 *  when any line fails nothing is written. Each added claim is written as CLAIM_ADDED, then the
 *  figures the paste moved. */
public class PasteClaims {

    public void paste(@Val PastedClaims pasted, @Val Sheet sheet, PersonRepository people, ClaimRepository claims,
            PeriodRepository periods, RateRepository rates, StatementRepository statements, Audit audit,
            HttpServletRequest http, Out<PasteClaimsResult> resultOut) throws InvalidClaimException {
        List<Person> persons = new ArrayList<>();
        for (PastedClaim line : pasted.lines()) {
            Person person = people.findBySheetIdAndNameOrAlias(sheet.getId(), line.name())
                    .orElseThrow(() -> new InvalidClaimException(
                            "Line " + line.line() + ": " + line.name() + " is not on this sheet."));
            try {
                LocalDate date = line.input().dateOn(sheet);
                ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "added", ClosedPeriods.dueByFor(person, sheet, date));
                RetiredPeople.refuseIfAfterRetirement(person, date);
                Corrections.refuseIfNotCorrecting(claims, sheet.getId(), person.getId(), line.input());
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException("Line " + line.line() + ": " + e.getMessage());
            }
            persons.add(person);
        }
        java.util.Set<String> refs = new java.util.HashSet<>();
        for (PastedClaim line : pasted.lines()) {
            String ref = line.input().ref();
            if (ref == null) {
                continue;
            }
            try {
                ClaimRefs.refuseIfUsed(claims, sheet.getId(), ref, null);
                if (!refs.add(ClaimRefs.key(ref))) {
                    throw new InvalidClaimException(ClaimRefs.usedMessage(ref));
                }
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException("Line " + line.line() + ": " + e.getMessage());
            }
        }
        String user = Audit.user(http);
        RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
        for (int i = 0; i < persons.size(); i++) {
            Person person = persons.get(i);
            ClaimInput input = pasted.lines().get(i).input();
            LocalDate date = input.dateOn(sheet);
            Claim claim = new Claim(sheet.getId(), person.getId(), input.amount(), date, input.note(),
                    input.corrects());
            claim.setRef(input.ref());
            claim.setDueBy(ClosedPeriods.dueByFor(person, sheet, date));
            claim.setDueTerms(ClosedPeriods.termsFor(person, sheet, date));
            claim.setLateEntry(ClosedPeriods.isLateEntry(periods, sheet.getId(), claim.getDueBy()));
            claim.setCorrectsDate(Corrections.correctedDate(claims, sheet.getId(), person.getId(), input));
            ClaimLog.record(claim, sheet, person, rates, user);
            claims.save(claim);
            claims.flush(); // each claim takes its place in the list in the order pasted
        }
        for (int i = 0; i < persons.size(); i++) {
            ClaimInput input = pasted.lines().get(i).input();
            audit.change("CLAIM_ADDED", sheet.getId(), user, "person=" + persons.get(i).getName(),
                    "amount=" + input.amount().setScale(2).toPlainString(), "date=" + input.dateOn(sheet)
                    + (input.ref() == null ? "" : " ref=" + input.ref()));
            if (ClosedPeriods.isLateEntry(periods, sheet.getId(),
                    ClosedPeriods.dueByFor(persons.get(i), sheet, input.dateOn(sheet)))) {
                audit.change("LATE_ENTRY", sheet.getId(), user, "person=" + persons.get(i).getName(),
                        "amount=" + input.amount().setScale(2).toPlainString(), "date=" + input.dateOn(sheet));
            }
        }
        RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit, user);
        resultOut.set(new PasteClaimsResult(persons.size()));
    }
}

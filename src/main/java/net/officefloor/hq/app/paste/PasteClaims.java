package net.officefloor.hq.app.paste;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimFields;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/paste: a DRAFT claim per pasted line, in order, for the named person. It is
 * one change: every line is checked (person on the sheet, period open, person not retired before the
 * date) before anything is written or audited, and the whole runs in one transaction.
 */
public class PasteClaims {
    private record Planned(Person person, ClaimFields fields) {
    }

    public void paste(@PathVariable("sheetId") String sheetId, @Val PasteLines lines, PersonStore people,
            ClaimStore claims, PeriodStore periods, SheetStore sheets,
            net.officefloor.hq.app.settings.SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<PasteResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        LocalDate today = settings.claimDate(sheet); // the entry date while set, else the sheet's today

        List<Planned> planned = new ArrayList<>();
        java.util.Set<String> refs = new java.util.HashSet<>();
        for (PasteLine line : lines.lines()) {
            try {
                Person person = people.findByName(sheet, line.name());
                if (person == null) {
                    throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
                }
                ClaimFields dated = line.claim().date() != null ? line.claim() : line.claim().dated(today);
                periods.refuseIfClosed(sheet, claims.dueByFor(sheet, person.id(), dated.date()));
                people.refuseIfRetiredBefore(sheet, person.id(), dated.date());
                String ref = dated.ref();
                if (ref != null) {
                    if (!refs.add(ref.toLowerCase(java.util.Locale.ROOT))) {
                        throw new InvalidSheetRequestException("The reference " + ref + " is repeated in the paste.");
                    }
                    claims.refuseUsedRef(sheet, null, ref);
                }
                planned.add(new Planned(person, dated));
            } catch (InvalidSheetRequestException e) {
                throw new InvalidSheetRequestException("Line " + line.number() + ": " + e.getMessage());
            }
        }

        List<Claim> added = new ArrayList<>();
        for (Planned p : planned) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            Claim claim = claims.add(sheet, p.person().id(), p.fields(), by);
            audit.record("CLAIM_ADDED sheet=" + sheet + " by=" + by + " person=" + p.person().name() + " amount="
                    + claim.amount() + " date=" + claim.date() + (claim.ref() != null ? " ref=" + claim.ref() : ""));
            if (claim.lateEntry()) {
                audit.record("LATE_ENTRY sheet=" + sheet + " by=" + by + " person=" + p.person().name()
                        + " amount=" + claim.amount() + " date=" + claim.date());
            }
            rollup.report(sheet, by, before);
            added.add(claim);
        }
        response.send(new PasteResult(added.size(), added));
    }
}

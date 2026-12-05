package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Checks every pasted line (name,amount,date,note; blank lines are skipped) with exactly the claim form's rules:
 * the name must be on the sheet (matched as names are compared), the fields must pass {@link ClaimFieldsCheck},
 * the due-by (the date — blank = the sheet's entry date, else its today — plus the terms it would get) must be in no
 * closed period, and the date not after the person's retirement. A note ending in " #<reference>" gives the claim
 * that reference (not part of its note), which must be free on the sheet and not given twice in the paste.
 * Throws on the first line that fails, so nothing is added; otherwise publishes the checked lines.
 */
public class CheckClaimPaste {
    public void check(@Val ClaimPasteRequest request, @Val Sheet sheet, PersonRepository people,
            PeriodRepository periods, net.officefloor.hq.app.setting.SettingsRepository settings,
            net.officefloor.hq.app.holiday.HolidayRepository holidays, ClaimRepository repository,
            Out<PastedClaims> checked)
            throws InvalidClaimException, ClaimInClosedPeriodException, ClaimAfterRetirementException {
        List<PastedClaim> lines = new ArrayList<>();
        java.util.Set<String> refs = new java.util.HashSet<>();
        String[] raw = request.text().split("\\r?\\n", -1);
        for (int i = 0; i < raw.length; i++) {
            String line = raw[i];
            if (line.isBlank()) continue;
            String at = "Line " + (i + 1) + ": ";
            String[] f = line.split(",", 4);
            if (f.length < 2) {
                throw new InvalidClaimException(at + "give name,amount,date,note.");
            }
            String name = f[0].trim();
            Person person = name.isEmpty() ? null : people.findByName(sheet.id(), name);
            if (person == null) {
                throw new InvalidClaimException(at + "no person named \"" + name + "\" is on this sheet.");
            }
            String note = f.length > 3 ? f[3].trim() : "";
            String ref = null;
            int hash = note.lastIndexOf(" #");
            if (hash >= 0) {
                ref = note.substring(hash + 2);
                note = note.substring(0, hash);
            }
            ValidClaim claim;
            try {
                claim = ClaimFieldsCheck.check(f[1], f.length > 2 ? f[2] : "", note, null, ref);
                RefGuard.check(sheet.id(), claim.ref(), null, repository);
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException(at + e.getMessage());
            }
            if (claim.ref() != null && !refs.add(claim.ref().toLowerCase(java.util.Locale.ROOT))) {
                throw new InvalidClaimException(at + "the reference \"" + claim.ref() + "\" is given twice in this paste.");
            }
            try {
                java.time.LocalDate date = claim.dateOr(settings.newClaimDate(sheet));
                ClosedPeriodGuard.check(sheet.id(), holidays.dueBy(sheet.id(), date, person.termsOn(settings, date)), periods);
            } catch (ClaimInClosedPeriodException e) {
                throw new ClaimInClosedPeriodException(at + e.getMessage());
            }
            try {
                RetirementGuard.check(person, claim.dateOr(settings.newClaimDate(sheet)));
            } catch (ClaimAfterRetirementException e) {
                throw new ClaimAfterRetirementException(at + e.getMessage());
            }
            lines.add(new PastedClaim(person, claim));
        }
        if (lines.isEmpty()) {
            throw new InvalidClaimException("Paste at least one line of name,amount,date,note.");
        }
        checked.set(new PastedClaims(lines));
    }
}

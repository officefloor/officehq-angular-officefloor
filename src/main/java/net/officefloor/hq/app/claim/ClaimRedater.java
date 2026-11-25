package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;

/** Re-dates one claim by the rules of a row's re-date (see {@link RedateClaim}), shared with the bulk re-date. */
final class ClaimRedater {

    private ClaimRedater() {
    }

    static Claim redate(String sheet, String user, long id, String raw, ClaimStore store, PeriodStore periods,
            PersonStore people, Audit audit, Rollup rollup, SettingsStore settings) throws InvalidClaimException {
        if (settings.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        if (!Role.STEWARD.equals(settings.role(sheet, user)))
            throw new InvalidClaimException("Only a steward can re-date a claim.");
        if (!"OPEN".equals(claim.status()) && !"PENDING".equals(claim.status()))
            throw new InvalidClaimException("Only an open or pending claim can be re-dated.");
        LocalDate old = LocalDate.parse(claim.date());
        ClaimGuard.notClosed(periods, sheet, claim);
        if (raw.isEmpty()) throw new InvalidClaimException("Enter the claim's new date.");
        LocalDate date;
        try {
            date = LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("Enter a date as yyyy-mm-dd.");
        }
        ClaimGuard.notAfterRetirement(people, sheet, claim.personId(), date);
        Rollup.Snapshot before = rollup.snapshot(sheet);
        if (!store.redate(sheet, id, claim.status(), old, date))
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        Claim saved = store.find(sheet, id);
        String[] base = saved.auditFields(store.personName(sheet, saved.personId()));
        String[] fields = java.util.Arrays.copyOf(base, base.length + 2);
        fields[base.length] = "old=" + old;
        fields[base.length + 1] = "new=" + date;
        audit.change("CLAIM_REDATED", sheet, user, fields);
        rollup.audit(sheet, user, before);
        return saved;
    }
}

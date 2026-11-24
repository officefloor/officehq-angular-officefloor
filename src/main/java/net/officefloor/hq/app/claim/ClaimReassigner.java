package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;

/**
 * The rules of moving one claim to another person, shared by the single move and the bulk move:
 * who may, which statuses, closed periods and retirement; writes CLAIM_REASSIGNED and the rollup
 * lines. A refusal throws and writes nothing.
 */
final class ClaimReassigner {
    private ClaimReassigner() {
    }

    /** Move claim {@code id} to {@code personId}; {@code sameAllowed} lets it "move" to its own person. */
    static Claim reassign(String sheet, String user, long id, Long personId, boolean sameAllowed, ClaimStore store,
            PersonStore people, PeriodStore periods, SettingsStore settings, Audit audit, Rollup rollup)
            throws InvalidClaimException {
        if (user == null || user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        String refusal = settings.refusal(sheet, user, "reassign", "move a claim to another person");
        if (refusal != null) throw new InvalidClaimException(refusal);
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        String status = claim.status();
        if (!"DRAFT".equals(status) && !"OPEN".equals(status) && !"PENDING".equals(status))
            throw new InvalidClaimException("Only a draft, open or pending claim can be moved.");
        if (personId == null) throw new InvalidClaimException("Choose the person to move the claim to.");
        Person to = people.find(sheet, personId);
        if (to == null) throw new InvalidClaimException("Choose a person on this sheet.");
        if (!sameAllowed && to.id() == claim.personId()) throw new InvalidClaimException("The claim is already this person's.");
        if (claim.corrects() != null)
            throw new InvalidClaimException("A correction stays with the person whose claim it corrects.");
        LocalDate date = LocalDate.parse(claim.date());
        ClaimGuard.notClosed(periods, sheet, claim);
        ClaimGuard.notAfterRetirement(people, sheet, to.id(), date);
        String fromName = store.personName(sheet, claim.personId());
        Rollup.Snapshot before = rollup.snapshot(sheet);
        if (!store.reassign(sheet, id, claim.personId(), status, to.id()))
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        // A numbered claim takes the next number in its sequence; its old number is never reused.
        if (claim.number() != null) {
            Claim moved = store.find(sheet, id);
            store.number(sheet, id, ClaimStatusChanger.numberingSequence(sheet, moved, periods, settings));
        }
        Claim saved = store.find(sheet, id);
        String[] base = saved.auditFields(to.name());
        String[] fields = java.util.Arrays.copyOf(base, base.length + 2);
        fields[base.length] = "from=" + fromName;
        fields[base.length + 1] = "to=" + to.name();
        audit.change("CLAIM_REASSIGNED", sheet, user, fields);
        rollup.audit(sheet, user, before);
        return saved;
    }
}

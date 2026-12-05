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
 * A line whose person, date and note match one of that person's claims as they stood before the paste (never one
 * the paste adds, never a VOID or DELETED one) updates that claim: the newest matching DRAFT no earlier line
 * already updates, which must not be locked to another user nor have lines when the amount differs; a line whose
 * matches hold no such DRAFT is refused.
 * Every line opens its claim, so a line is refused too when the sheet has a maximum of open claims per person and
 * the line's person would then have more OPEN or PENDING claims than it (those before the paste plus the paste's
 * earlier lines for them).
 * Throws on the first line that fails, so nothing is added; otherwise publishes the checked lines.
 */
public class CheckClaimPaste {
    public void check(@Val ClaimPasteRequest request, @Val Sheet sheet, PersonRepository people,
            PeriodRepository periods, net.officefloor.hq.app.setting.SettingsRepository settings,
            net.officefloor.hq.app.holiday.HolidayRepository holidays, ClaimRepository repository,
            ClaimLocks locks, ClaimLines claimLines, jakarta.servlet.http.HttpServletRequest http,
            Out<PastedClaims> checked)
            throws InvalidClaimException, ClaimInClosedPeriodException, ClaimAfterRetirementException,
            ClaimLockedException {
        String user = net.officefloor.hq.app.AuditLine.user(http);
        List<Claim> before = repository.list(sheet.id()); // newest first
        java.util.Set<Long> taken = new java.util.HashSet<>();
        List<PastedClaim> lines = new ArrayList<>();
        java.util.Set<String> refs = new java.util.HashSet<>();
        Integer maxOpen = settings.maxOpen(sheet.id());
        java.util.Map<Long, Long> openCount = new java.util.HashMap<>();
        for (Claim c : before) {
            if (c.status().isOpen()) openCount.merge(c.personId(), 1L, Long::sum);
        }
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
            Claim draft = null;
            try {
                claim = ClaimFieldsCheck.check(f[1], f.length > 2 ? f[2] : "", note, null, ref);
                java.time.LocalDate on = claim.dateOr(settings.newClaimDate(sheet));
                String text = claim.note() == null ? "" : claim.note();
                boolean matched = false;
                for (Claim c : before) {
                    if (c.personId() != person.id() || !on.equals(c.date())
                            || !text.equals(c.note() == null ? "" : c.note())
                            || c.status() == ClaimStatus.VOID || c.status() == ClaimStatus.DELETED) continue;
                    matched = true;
                    if (c.status() == ClaimStatus.DRAFT && !taken.contains(c.id())) {
                        draft = c;
                        break;
                    }
                }
                if (matched && draft == null) {
                    throw new InvalidClaimException("the claim of " + person.name() + " on " + on
                            + " with this note is not a DRAFT, so it cannot be updated.");
                }
                RefGuard.check(sheet.id(), claim.ref(), draft == null ? null : draft.id(), repository);
                if (draft != null) {
                    taken.add(draft.id());
                    if (claim.amountCents() != draft.amountCents() && claimLines.has(draft.id())) {
                        throw new InvalidClaimException("the claim's amount is the sum of its lines; it cannot be typed.");
                    }
                    String holder = locks.lockedBy(sheet.id(), draft.id());
                    if (holder != null && !holder.equals(user)) {
                        throw new ClaimLockedException(at + "the claim is being edited by " + holder
                                + "; try again once they are done.");
                    }
                }
            } catch (InvalidClaimException e) {
                throw new InvalidClaimException(at + e.getMessage());
            }
            if (claim.ref() != null && !refs.add(claim.ref().toLowerCase(java.util.Locale.ROOT))) {
                throw new InvalidClaimException(at + "the reference \"" + claim.ref() + "\" is given twice in this paste.");
            }
            try {
                java.time.LocalDate date = claim.dateOr(settings.newClaimDate(sheet));
                ClosedPeriodGuard.check(sheet.id(), draft != null ? draft.dueBy()
                        : holidays.dueBy(sheet.id(), date, person.termsForNewClaim(settings)), periods);
            } catch (ClaimInClosedPeriodException e) {
                throw new ClaimInClosedPeriodException(at + e.getMessage());
            }
            try {
                RetirementGuard.check(person, claim.dateOr(settings.newClaimDate(sheet)));
            } catch (ClaimAfterRetirementException e) {
                throw new ClaimAfterRetirementException(at + e.getMessage());
            }
            if (maxOpen != null) {
                long open = openCount.getOrDefault(person.id(), 0L);
                if (open >= maxOpen) {
                    throw new InvalidClaimException(at + person.name() + " already has " + open + " open claim"
                            + (open == 1 ? "" : "s") + ", the sheet's maximum.");
                }
                openCount.put(person.id(), open + 1);
            }
            lines.add(new PastedClaim(person, claim, draft));
        }
        if (lines.isEmpty()) {
            throw new InvalidClaimException("Paste at least one line of name,amount,date,note.");
        }
        checked.set(new PastedClaims(lines));
    }
}

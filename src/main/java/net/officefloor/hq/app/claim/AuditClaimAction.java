package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonWatchRepository;
import net.officefloor.hq.app.person.Watchers;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;
import jakarta.servlet.http.HttpServletRequest;

/** Record the claim's status change in the audit file (once the change is written), with the claim's
 *  number at the end when it has one (a voided claim keeps it), and, when settled, the due it was fixed at
 *  (n/a when its grade had no rate). */
public class AuditClaimAction {

    public void audit(@Val ClaimAction action, @Val Claim claim, @Val ClaimNumber number, @Val ClaimReason reason,
            @Val Sheet sheet, @Val SettleAsOf asOf,
            ClaimRepository repository, PersonRepository people, PersonWatchRepository watches, Audit audit,
            HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        record(action, claim, number, reason, sheet, people, audit, Audit.user(http), asOf.date());
        notifyWatchers(action, claim, number, sheet, people, watches, audit, Audit.user(http));
    }

    /** When the change settled the claim (a settle that did not leave it PENDING, or an approve), write
     *  a NOTIFY line for each user watching its person, by {@code user}. */
    static void notifyWatchers(ClaimAction action, Claim claim, ClaimNumber number, Sheet sheet,
            PersonRepository people, PersonWatchRepository watches, Audit audit, String user) {
        boolean settled = claim.getStatus() == ClaimStatus.SETTLED
                && (action == ClaimAction.SETTLE || action == ClaimAction.APPROVE);
        if (!settled) {
            return;
        }
        String person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).map(Person::getName).orElse("");
        Watchers.notify(claim.getPersonId(), person, number.value(),
                sheet, watches, audit, user);
    }

    /** Write the claim's status-change line, by {@code user}. */
    static void record(ClaimAction action, Claim claim, ClaimNumber number, ClaimReason reason, Sheet sheet,
            PersonRepository people, Audit audit, String user) {
        record(action, claim, number, reason, sheet, people, audit, user, null);
    }

    /** As {@link #record(ClaimAction, Claim, ClaimNumber, ClaimReason, Sheet, PersonRepository, Audit, String)};
     *  a settle as of a date ({@code on}, not null) ends with on=<date>. */
    static void record(ClaimAction action, Claim claim, ClaimNumber number, ClaimReason reason, Sheet sheet,
            PersonRepository people, Audit audit, String user, java.time.LocalDate on) {
        String person = people.findByIdAndSheetId(claim.getPersonId(), sheet.getId()).map(Person::getName).orElse("");
        if (action == ClaimAction.REVIEW) {
            String[] base = { "person=" + person, "amount=" + claim.getAmount().setScale(2).toPlainString(),
                    "date=" + claim.getDate() };
            audit.change(ClaimAction.REVIEW.event(), sheet.getId(), user, base);
            if (number.value() == null) {
                audit.change(ClaimAction.OPEN.event(), sheet.getId(), user, base);
            } else {
                audit.change(ClaimAction.OPEN.event(), sheet.getId(), user, base[0], base[1], base[2],
                        "number=" + number.value());
            }
            return;
        }
        List<String> fields = new ArrayList<>(List.of("person=" + person,
                "amount=" + claim.getAmount().setScale(2).toPlainString(), "date=" + claim.getDate()));
        if (number.value() != null) {
            fields.add("number=" + number.value());
        }
        boolean pending = claim.getStatus() == ClaimStatus.PENDING;
        if ((action == ClaimAction.SETTLE && !pending) || action == ClaimAction.APPROVE) {
            fields.add("due=" + (claim.getSettledDue() == null ? "n/a" : claim.getSettledDue().toPlainString()));
            if (action == ClaimAction.SETTLE && on != null) {
                fields.add("on=" + on);
            }
        }
        if (action == ClaimAction.VOID && claim.voidedFromSettled()) {
            fields.add("reversed=" + (claim.getSettledDue() == null ? "n/a" : claim.getSettledDue().setScale(2).toPlainString()));
        }
        if (action == ClaimAction.REJECT || (action == ClaimAction.VOID && !reason.value().isEmpty())) {
            fields.add("reason=" + reason.value());
        }
        String event = pending && action == ClaimAction.SETTLE ? ClaimAction.PENDING_EVENT
                : action == ClaimAction.OPEN && claim.getStatus() == ClaimStatus.REVIEW ? ClaimAction.REVIEW_EVENT
                : action.event();
        audit.change(event, sheet.getId(), user, fields.toArray(String[]::new));
    }
}

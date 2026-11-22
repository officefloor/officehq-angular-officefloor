package net.officefloor.hq.app.claim;

import java.math.RoundingMode;
import net.officefloor.hq.app.person.Person;

/** The audit line for a claim added or changed (number at the end when it has one): amount as shown (two decimals), date yyyy-mm-dd. */
final class ClaimAudit {
    private ClaimAudit() {
    }

    static String line(String event, String user, Person person, Claim claim) {
        return event + " sheet=" + claim.sheetId() + " by=" + user
                + " person=" + person.name()
                + " amount=" + claim.amount().setScale(2, RoundingMode.HALF_UP).toPlainString()
                + " date=" + claim.date()
                + (claim.number() == null ? "" : " number=" + claim.number());
    }

    /** CLAIM_ADDED: the claim's line, with ref=<reference> at its end when it has one, then tags=<sorted, comma separated> when it has any. */
    static String added(String user, Person person, Claim claim) {
        return line("CLAIM_ADDED", user, person, claim) + (claim.ref() == null ? "" : " ref=" + claim.ref())
                + (claim.tags() == null ? "" : " tags=" + claim.tags());
    }
}

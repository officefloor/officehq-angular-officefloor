package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A claim made by a person on a sheet, as stored. Its number is null unless it is opened or settled.
 * Its settled due is the due fixed when it was settled; null while it is live (not settled, or
 * settled while its grade had no rate). Its opened-by is the user who opened it; null until opened.
 * Stated says the person's last statement bound it; its stated due is the figure it was bound to
 * (null when it had none then, n/a).
 */
public record Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note,
        ClaimStatus status, Integer number, BigDecimal settledDue, String openedBy, boolean stated,
        BigDecimal statedDue) {

    Claim withStatus(ClaimStatus to, Integer number) {
        return new Claim(id, sheetId, personId, amount, date, note, to, number, settledDue, openedBy, stated, statedDue);
    }

    Claim withSettledDue(BigDecimal due) {
        return new Claim(id, sheetId, personId, amount, date, note, status, number, due, openedBy, stated, statedDue);
    }

    Claim withOpenedBy(String by) {
        return new Claim(id, sheetId, personId, amount, date, note, status, number, settledDue, by, stated, statedDue);
    }

    /** The claim bound by a statement to a figure (null for n/a), or unbound when not stated. */
    public Claim withStated(boolean bound, BigDecimal due) {
        return new Claim(id, sheetId, personId, amount, date, note, status, number, settledDue, openedBy, bound,
                bound ? due : null);
    }

    /** Whether the claim counts toward claimed and due: open and settled claims do. */
    public boolean counts() {
        return status == ClaimStatus.OPEN || status == ClaimStatus.SETTLED;
    }

    /**
     * Whether the claim counts in the live totals (claimed, due-total, the sheet's totals and a period's
     * total) when its person is or is not on hold: a held person's open claims do not.
     */
    public boolean countsLive(boolean personHeld) {
        return status == ClaimStatus.SETTLED || (status == ClaimStatus.OPEN && !personHeld);
    }
}

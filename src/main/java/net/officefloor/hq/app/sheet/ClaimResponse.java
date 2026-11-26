package net.officefloor.hq.app.sheet;

/**
 * A claim on a person: its amount with two decimals, its date (yyyy-mm-dd), its note, and its due (the
 * amount at its person's grade's rate; null when that grade has no rate) and its status (DRAFT, OPEN,
 * SETTLED or VOID), and its number (null when it has none: a draft or a voided claim).
 */
public record ClaimResponse(long id, String amount, String date, String note, String due,
        String status, Long number) {
}

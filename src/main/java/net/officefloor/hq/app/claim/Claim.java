package net.officefloor.hq.app.claim;

/**
 * A claim as the screen shows it: its id, its person, amount (two decimals), date (ISO), note and
 * status (DRAFT, OPEN, PENDING, SETTLED, VOID or DELETED: a deleted draft, counted nowhere), its number on the sheet (null while a draft; a voided claim keeps it),
 * the due fixed when it was settled (two decimals; null when not settled or settled with no rate),
 * who opened it (null when it was never opened), whether it is bound by its person's latest
 * statement, the figure it is bound to (two decimals; null when unbound or bound with no rate), and
 * the number of the settled claim it corrects (null unless it is a correction: a negative amount),
 * and the date its rounding goes by (ISO): its own date, or for a correction the date of the claim
 * it corrects, and its due-by (ISO): fixed when it was created as the terms-th business day after its date, by the terms of its
 * person's grade in force on that date, its status log (oldest first), and the date it was last
 * deferred until (ISO; null when never deferred): an OPEN claim is deferred while the sheet's today
 * is before that date (see {@link #deferredOn}), its proofs count, and the number of the claim it
 * was split from (null unless it was split off another claim), and who holds its editor open
 * (its lock; null when no one does), and whether it is a late entry (added while its period was
 * soft-closed), and the last day (the sheet's today, ISO) a reminder was written for it (null when
 * never reminded), and its external reference (null when it has none), and its tags (sorted; empty when none), and its comments (oldest first), and the number of the settle batch that settled it (null when it was settled one at a time or never settled),
 * and its lines (in the order added; empty when it has none): with lines its amount is their total,
 * and when it was added (the id it was first added under; a forward-only rate applies only to claims
 * added after it was saved), and whether a steward waived its late charge (a waived claim bears no
 * late charge from then on), and whether its bound figure is its whole due as shown (late charge and
 * floor included; a statement binds that now) rather than a rate figure its late charge is added to,
 * and how many of its proofs are photos (the rest are receipts), and whether it is held (a held claim
 * still counts in every total), and its shares held by other people (in the order added; empty when none),
 * and the user a steward assigned its review to (null when never assigned).
 */
public record Claim(long id, long personId, String amount, String date, String note, String status,
        String number, String due, String openedBy, boolean stated, String statedDue, String corrects,
        String roundOn, String dueBy, java.util.List<ClaimLogEntry> log, String deferredUntil, int proofs,
        String splitFrom, String lockedBy, boolean lateEntry, String remindedOn, String ref,
        java.util.List<String> tags, java.util.List<ClaimComment> comments, Integer batch,
        java.util.List<ClaimLine> lines, long added, boolean waived, boolean statedWhole, int photoProofs, boolean held,
        java.util.List<ClaimShare> shares, String reviewUser) implements java.io.Serializable {

    /** This claim with its status log, oldest first. */
    Claim withLog(java.util.List<ClaimLogEntry> entries) {
        return new Claim(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue,
                corrects, roundOn, dueBy, java.util.List.copyOf(entries), deferredUntil, proofs, splitFrom, lockedBy, lateEntry, remindedOn, ref, tags, comments, batch, lines, added, waived, statedWhole, photoProofs, held, shares, reviewUser);
    }

    /** This claim with its comments, oldest first. */
    Claim withComments(java.util.List<ClaimComment> entries) {
        return new Claim(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue,
                corrects, roundOn, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, remindedOn, ref, tags,
                java.util.List.copyOf(entries), batch, lines, added, waived, statedWhole, photoProofs, held, shares, reviewUser);
    }

    /** This claim with its shares, in the order added. */
    Claim withShares(java.util.List<ClaimShare> entries) {
        return new Claim(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue,
                corrects, roundOn, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, remindedOn, ref, tags,
                comments, batch, lines, added, waived, statedWhole, photoProofs, held, java.util.List.copyOf(entries), reviewUser);
    }

    /** This claim with its lines, in the order added. */
    Claim withLines(java.util.List<ClaimLine> entries) {
        return new Claim(id, personId, amount, date, note, status, number, due, openedBy, stated, statedDue,
                corrects, roundOn, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, remindedOn, ref, tags,
                comments, batch, java.util.List.copyOf(entries), added, waived, statedWhole, photoProofs, held, shares, reviewUser);
    }

    /** The claim's status at the end of the day {@code end} (ISO), as its status log records it: the
     *  last status set on or before that day; null when the claim was added after it. A claim with
     *  no log keeps its status now. */
    public String statusAsOf(String end) {
        if (log == null || log.isEmpty()) return status;
        String at = null;
        for (ClaimLogEntry e : log) if (e.on().compareTo(end) <= 0) at = e.status();
        return at;
    }

    /** This claim as it stood with another status (everything else as now). */
    public Claim withStatus(String other) {
        return new Claim(id, personId, amount, date, note, other, number, due, openedBy, stated, statedDue,
                corrects, roundOn, dueBy, log, deferredUntil, proofs, splitFrom, lockedBy, lateEntry, remindedOn, ref, tags, comments, batch, lines, added, waived, statedWhole, photoProofs, held, shares, reviewUser);
    }

    /** How many of the claim's proofs are of the kind: photo, or receipt (every proof not a photo). */
    public int proofsOf(String kind) {
        return "photo".equals(kind) ? photoProofs : "receipt".equals(kind) ? proofs - photoProofs : 0;
    }

    /** True when the claim is OPEN and deferred until a date after {@code today}: it then counts in no
     *  total, is not overdue, cannot be settled and is left unbound by a statement. A claim a statement
     *  binds is not deferred while bound: it counts and can be settled (or sent on to PENDING); the
     *  deferral takes effect only once the binding ends, when it holds that claim (OPEN, PENDING or
     *  SETTLED) out of every total until its date. */
    public boolean deferredOn(java.time.LocalDate today) {
        return ("OPEN".equals(status) || "PENDING".equals(status) || "SETTLED".equals(status))
                && !stated && deferredUntil != null && today != null
                && java.time.LocalDate.parse(deferredUntil).isAfter(today);
    }

    public static String money(long cents) {
        long a = Math.abs(cents);
        return (cents < 0 ? "-" : "") + String.format("%d.%02d", a / 100, a % 100);
    }

    /** The claim's audit fields: person, amount, date, then number=<n> when it has a number. */
    String[] auditFields(String person) {
        String[] base = {"person=" + person, "amount=" + amount, "date=" + date};
        if (number == null) return base;
        String[] out = java.util.Arrays.copyOf(base, base.length + 1);
        out[base.length] = "number=" + number;
        return out;
    }

    /** The fields of its CLAIM_ADDED line: person, amount, date, then ref=<reference> when it has one,
     *  then tags=<comma separated, sorted> when it has any. */
    String[] addedFields(String person) {
        java.util.List<String> out = new java.util.ArrayList<>(java.util.List.of("person=" + person, "amount=" + amount, "date=" + date));
        if (ref != null) out.add("ref=" + ref);
        if (tags != null && !tags.isEmpty()) out.add("tags=" + String.join(",", tags));
        return out.toArray(new String[0]);
    }

    /** Stored tags ("a,b"; null or blank for none) as a sorted list. */
    public static java.util.List<String> tagList(String stored) {
        if (stored == null || stored.isBlank()) return java.util.List.of();
        return java.util.List.of(stored.split(","));
    }
}

package net.officefloor.hq.app.claim;

import java.util.List;

/** A claim as the screen receives it: the amount with two decimals, the date as yyyy-mm-dd, the due fixed at settling ("" when none), who opened it ("" when never opened),
 *  whether a statement binds it and the bound figure ("" when not bound or bound at n/a), the number a correction corrects ("" when not a correction)
 *  and the date that decides how its figures round (the corrected claim's date for a correction, else its own), and the due-by fixed when it was created, and its status log (oldest first), and the number of the claim it was split from ("" when none), and who holds its editor lock ("" when no one), and whether it is a late entry (added while its period was soft-closed), and the last day it was reminded ("" when never), and its external reference ("" when none), and its tags sorted, comma and space separated ("" when none), and the reason it was voided with ("" when none), and its comments (oldest first, "<user> on <date>: <text>"), and the number of the bulk settle batch that settled it ("" when none or settled one at a time), and its lines (in the order added, "<label> <qty> x <unit>"), and the sheet-today it last went to REVIEW ("" when never), and whether its late charge is waived, and how many of its proofs are receipts and photos, and whether it is held, and the shares others hold of it (in the order added), and the user it is assigned to review ("" when none). */
public record ClaimResponse(String id, String personId, String amount, String date, String note, String status,
        String number, String settledDue, String openedBy, boolean stated, String statedDue, String corrects,
        String roundDate, String dueBy, List<String> log, String deferredUntil, int proofs, String splitFrom,
        String lockedBy, boolean lateEntry, String remindedOn, String ref, String tags, String voidReason, List<String> comments, String batch,
        List<String> lines, String reviewOn, boolean waived, int proofsReceipt, int proofsPhoto, boolean held,
        List<Share> shares, String reviewAssigned, String pendingOn) {
    /** A share as the screen receives it: the holder's id and the percent with two decimals. */
    public record Share(String personId, String share) {
    }

    private static final java.util.regex.Pattern REVIEW_LOG = java.util.regex.Pattern.compile("^REVIEW by .* on (\\d{4}-\\d{2}-\\d{2}) due=.*$");

    /** The sheet-today the claim last went to REVIEW, from its status log ("" when never). */
    static String reviewOn(List<String> log) {
        String on = "";
        if (log != null) {
            for (String line : log) {
                var m = REVIEW_LOG.matcher(line);
                if (m.matches()) on = m.group(1);
            }
        }
        return on;
    }

    private static final java.util.regex.Pattern PENDING_LOG = java.util.regex.Pattern.compile("^PENDING by .* on (\\d{4}-\\d{2}-\\d{2}) due=.*$");

    /** The sheet-today the claim last went to PENDING, from its status log ("" when never). */
    static String pendingOn(List<String> log) {
        String on = "";
        if (log != null) {
            for (String line : log) {
                var m = PENDING_LOG.matcher(line);
                if (m.matches()) on = m.group(1);
            }
        }
        return on;
    }

    public static ClaimResponse from(Claim c) {
        return new ClaimResponse(Long.toString(c.id()), Long.toString(c.personId()),
                c.amount().toPlainString(), c.date().toString(), c.note(), c.status().name(),
                c.number() == null ? "" : c.number(),
                c.settledDue() == null ? "" : c.settledDue().setScale(2).toPlainString(),
                c.openedBy() == null ? "" : c.openedBy(), c.stated(),
                c.statedDue() == null ? "" : c.statedDue().setScale(2).toPlainString(),
                c.corrects() == null ? "" : c.corrects(),
                (c.roundDate() == null ? c.date() : c.roundDate()).toString(),
                c.dueBy() == null ? "" : c.dueBy().toString(), c.log(),
                c.deferredUntil() == null ? "" : c.deferredUntil().toString(), c.proofs(),
                c.splitFrom() == null ? "" : c.splitFrom(),
                c.lockedBy() == null ? "" : c.lockedBy(), c.lateEntry(),
                c.remindedOn() == null ? "" : c.remindedOn().toString(),
                c.ref() == null ? "" : c.ref(),
                c.tags() == null ? "" : c.tags().replace(",", ", "),
                c.voidReason() == null ? "" : c.voidReason(),
                c.comments() == null ? List.of() : c.comments(),
                c.settleBatch() == null ? "" : c.settleBatch().toString(),
                c.lines() == null ? List.of() : c.lines(), reviewOn(c.log()), c.waived(),
                c.proofsOf("receipt"), c.proofsOf("photo"), c.held(),
                c.shares() == null ? List.of() : c.shares().stream()
                        .map(h -> new Share(Long.toString(h.personId()), h.share().setScale(2).toPlainString())).toList(),
                c.reviewAssignee() == null ? "" : c.reviewAssignee(), pendingOn(c.log()));
    }
}

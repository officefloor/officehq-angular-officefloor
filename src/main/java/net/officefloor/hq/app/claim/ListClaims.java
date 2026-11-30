package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.hq.app.AsOfDate;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** Responds with every claim on the sheet, newest first (as they stood on the as-of date, when given: no locks, and only the settle batches and reminders made by then). */
public class ListClaims {
    public void list(@PathVariable("sheetId") String sheetId, @RequestParam(value = "asOf", required = false) String asOf,
            ClaimRepository repository, ObjectResponse<List<ClaimResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        var date = AsOfDate.parse(asOf);
        if (date != null) {
            var logs = repository.logsAsOf(id, date);
            var comments = repository.commentsAsOf(id, date);
            var seqs = repository.addedSeqsOf(id);
            var batches = repository.batchesAsOf(id, date);
            // a reminder is made on the sheet's today: one made by the date shows
            var reminders = repository.remindersOf(id);
            reminders.values().removeIf(on -> java.time.LocalDate.parse(on).isAfter(date));
            var waived = repository.waivedOf(id, date);
            // a proof is never removed: as many of the proofs held then are photos as are now, at most
            var photos = repository.proofPhotosOf(id);
            var shares = repository.sharesOf(id, date);
            response.send(repository.listAsOf(id, date).stream()
                    .map(c -> ClaimResponse.from(c, logs.getOrDefault(c.id(), List.of())).withReminded(reminders.get(c.id())).withComments(comments.get(c.id())).withBatch(batches.get(c.id())).withSeq(seqs.get(c.id())).withWaived(waived.contains(c.id()))
                            .withProofPhotos(Math.min(c.proofs(), photos.getOrDefault(c.id(), 0))).withShares(shares.get(c.id()))).toList());
            return;
        }
        var logs = repository.logsOf(id);
        var locks = repository.locksOf(id);
        var reminders = repository.remindersOf(id);
        var comments = repository.commentsOf(id);
        var batches = repository.batchesOf(id);
        var lines = repository.linesOf(id);
        var seqs = repository.addedSeqsOf(id);
        var waived = repository.waivedOf(id, null);
        var photos = repository.proofPhotosOf(id);
        var shares = repository.sharesOf(id, (java.time.LocalDate) null);
        var reviews = repository.reviewAssignedOf(id);
        response.send(repository.list(id).stream()
                .map(c -> ClaimResponse.from(c, logs.getOrDefault(c.id(), List.of())).withLockedBy(locks.get(c.id())).withReminded(reminders.get(c.id())).withComments(comments.get(c.id())).withBatch(batches.get(c.id())).withLines(lines.get(c.id())).withSeq(seqs.get(c.id())).withWaived(waived.contains(c.id()))
                        .withProofPhotos(photos.getOrDefault(c.id(), 0)).withShares(shares.get(c.id())).withReviewAssigned(reviews.get(c.id())))
                .toList());
    }
}

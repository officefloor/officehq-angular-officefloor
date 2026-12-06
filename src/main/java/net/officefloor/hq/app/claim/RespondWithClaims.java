package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.history.AsOfView;
import net.officefloor.hq.app.history.SheetHistory;
import net.officefloor.hq.app.history.SheetSnapshot;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Responds with every claim on the sheet, newest first; at the screen's as-of date, as they stood at the end of
 * it (with their status logs as they then were, and none locked).
 */
public class RespondWithClaims {
    public void respond(@PathVariable("sheetId") String sheetId, HttpServletRequest request,
            ClaimRepository repository, ClaimLog log, ClaimLocks locks, SheetHistory history, ClaimComments comments, ClaimLines claimLines, ClaimShares shares,
            ObjectResponse<List<ClaimResponse>> response) {
        String sheet = sheetId.trim();
        LocalDate asOf = AsOfView.of(request);
        Map<Long, List<ClaimShares.Share>> shared = shares.bySheet(sheet, asOf);
        if (asOf != null) {
            SheetSnapshot then = history.asOfOrEmpty(sheet, asOf);
            Map<Long, List<String>> said = comments.linesBySheet(sheet, asOf);
            Map<Long, List<String>> itemised = claimLines.linesBySheet(sheet);
            Map<Long, Integer> photos = repository.photoProofsBySheet(sheet);
            response.send(then.claims().stream()
                    .map(c -> ClaimResponse.from(c, then.claimLog().getOrDefault(c.id(), List.of()), null, then.voidReason(c.id()),
                            said.getOrDefault(c.id(), List.of()))
                            .withLines(itemised.getOrDefault(c.id(), List.of()))
                            .withPhotoProofs(photos.getOrDefault(c.id(), 0))
                        .withShares(shared.getOrDefault(c.id(), List.of())))
                    .toList());
            return;
        }
        Map<Long, List<String>> lines = log.linesBySheet(sheet);
        Map<Long, String> locked = locks.bySheet(sheet);
        Map<Long, String> reasons = repository.voidReasons(sheet);
        Map<Long, List<String>> said = comments.linesBySheet(sheet, null);
        Map<Long, Integer> batches = repository.settleBatches(sheet);
        Map<Long, List<String>> itemised = claimLines.linesBySheet(sheet);
        Map<Long, Integer> photos = repository.photoProofsBySheet(sheet);
        Map<Long, String> assigned = repository.reviewAssignedBySheet(sheet);
        response.send(repository.list(sheet).stream()
                .map(c -> ClaimResponse.from(c, lines.getOrDefault(c.id(), List.of()), locked.get(c.id()),
                        reasons.get(c.id()), said.getOrDefault(c.id(), List.of()), batches.get(c.id())).withLines(itemised.getOrDefault(c.id(), List.of()))
                        .withPhotoProofs(photos.getOrDefault(c.id(), 0))
                        .withShares(shared.getOrDefault(c.id(), List.of()))
                        .withReviewAssigned(assigned.get(c.id())))
                .toList());
    }
}

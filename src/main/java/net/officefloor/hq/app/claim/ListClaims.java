package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with every claim on the sheet, newest first. */
public class ListClaims {
    public void list(@PathVariable("sheetId") String sheetId, ClaimRepository repository,
            ObjectResponse<List<ClaimResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        var logs = repository.logsOf(id);
        var locks = repository.locksOf(id);
        response.send(repository.list(id).stream()
                .map(c -> ClaimResponse.from(c, logs.getOrDefault(c.id(), List.of())).withLockedBy(locks.get(c.id())))
                .toList());
    }
}

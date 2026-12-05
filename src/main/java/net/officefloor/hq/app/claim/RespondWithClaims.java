package net.officefloor.hq.app.claim;

import java.util.List;
import java.util.Map;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with every claim on the sheet, newest first. */
public class RespondWithClaims {
    public void respond(@PathVariable("sheetId") String sheetId, ClaimRepository repository, ClaimLog log,
            ObjectResponse<List<ClaimResponse>> response) {
        String sheet = sheetId.trim();
        Map<Long, List<String>> lines = log.linesBySheet(sheet);
        response.send(repository.list(sheet).stream()
                .map(c -> ClaimResponse.from(c, lines.getOrDefault(c.id(), List.of()))).toList());
    }
}

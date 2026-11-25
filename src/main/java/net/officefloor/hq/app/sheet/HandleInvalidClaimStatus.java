package net.officefloor.hq.app.sheet;

import java.util.Map;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Refuses an unknown status with 400 and a change not allowed from the claim's status with 409. */
public class HandleInvalidClaimStatus {
    public void handle(@Parameter InvalidClaimStatusException ex,
            ObjectResponse<ResponseEntity<Map<String, String>>> response) {
        response.send(new ResponseEntity<>(Map.of("error", ex.getMessage()),
                ex.isConflict() ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST));
    }
}

package net.officefloor.hq.app.sheet;

import java.util.Map;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Refuses an invalid void reason with 400. */
public class HandleInvalidVoidReason {
    public void handle(@Parameter InvalidVoidReasonException ex,
            ObjectResponse<ResponseEntity<Map<String, String>>> response) {
        response.send(new ResponseEntity<>(Map.of("error", ex.getMessage()), HttpStatus.BAD_REQUEST));
    }
}

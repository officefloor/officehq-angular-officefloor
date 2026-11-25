package net.officefloor.hq.app.sheet;

import java.util.Map;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Refuses archiving by anyone but a steward with 403. */
public class HandleArchiveRefused {
    public void handle(@Parameter ArchiveRefusedException ex,
            ObjectResponse<ResponseEntity<Map<String, String>>> response) {
        response.send(new ResponseEntity<>(Map.of("error", ex.getMessage()), HttpStatus.FORBIDDEN));
    }
}

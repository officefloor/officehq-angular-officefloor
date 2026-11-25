package net.officefloor.hq.app.sheet;

import java.util.Map;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Refuses an edit of a person not on the sheet with 404. */
public class HandlePersonNotFound {
    public void handle(@Parameter PersonNotFoundException ex,
            ObjectResponse<ResponseEntity<Map<String, String>>> response) {
        response.send(new ResponseEntity<>(Map.of("error", ex.getMessage()), HttpStatus.NOT_FOUND));
    }
}

package net.officefloor.hq.app.sheet;

import java.util.Map;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Refuses a change made from a screen showing the sheet as of a date with 403. */
public class HandleAsOfRefused {
    public void handle(@Parameter AsOfRefusedException ex,
            ObjectResponse<ResponseEntity<Map<String, String>>> response) {
        response.send(new ResponseEntity<>(Map.of("error", ex.getMessage()), HttpStatus.FORBIDDEN));
    }
}

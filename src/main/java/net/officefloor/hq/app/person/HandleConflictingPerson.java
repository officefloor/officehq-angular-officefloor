package net.officefloor.hq.app.person;

import java.util.Map;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** An edit from an out-of-date version is a 409 with the reason and the person as now stored. */
public class HandleConflictingPerson {
    public void handle(@Parameter PersonConflictException ex,
            ObjectResponse<ResponseEntity<Map<String, Object>>> response) {
        response.send(new ResponseEntity<>(Map.of("error", ex.getMessage(), "person", ex.current()),
                HttpStatus.CONFLICT));
    }
}

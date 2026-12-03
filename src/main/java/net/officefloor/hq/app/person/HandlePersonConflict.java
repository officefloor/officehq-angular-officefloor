package net.officefloor.hq.app.person;

import java.util.Map;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** 409 with the message and the person as stored now, so the editor can show their values. */
public class HandlePersonConflict {
    public void handle(@Parameter PersonConflictException ex,
            ObjectResponse<ResponseEntity<Map<String, Object>>> response) {
        response.send(new ResponseEntity<>(Map.of("error", ex.getMessage(), "current", ex.current()),
                HttpStatus.CONFLICT));
    }
}

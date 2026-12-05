package net.officefloor.hq.app.holiday;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the holiday just added. */
public class RespondWithHolidayCreated {
    public void respond(@Parameter Holiday holiday, ObjectResponse<ResponseEntity<HolidayResponse>> response) {
        response.send(new ResponseEntity<>(HolidayResponse.from(holiday.date()), HttpStatus.CREATED));
    }
}

package net.officefloor.hq.app.holiday;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the added holiday. */
public class RespondWithHolidayCreated {
    public void respond(@Val ValidHoliday holiday, ObjectResponse<ResponseEntity<HolidayResponse>> response) {
        response.send(new ResponseEntity<>(new HolidayResponse(holiday.date().toString()), HttpStatus.CREATED));
    }
}

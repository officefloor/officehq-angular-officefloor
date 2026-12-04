package net.officefloor.hq.app.period;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the period just added. */
public class RespondWithPeriodCreated {
    public void respond(@Parameter Period period, ObjectResponse<ResponseEntity<PeriodResponse>> response) {
        response.send(new ResponseEntity<>(PeriodResponse.from(period), HttpStatus.CREATED));
    }
}

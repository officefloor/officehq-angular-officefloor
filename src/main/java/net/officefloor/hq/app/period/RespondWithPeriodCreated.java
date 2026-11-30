package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the period as added. */
public class RespondWithPeriodCreated {
    public void respond(@Val Period period, PeriodRepository repository, ObjectResponse<ResponseEntity<PeriodResponse>> response) {
        response.send(new ResponseEntity<>(PeriodResponse.from(period, repository.isLocked(period.id()),
                repository.claimsCount(period)), HttpStatus.CREATED));
    }
}

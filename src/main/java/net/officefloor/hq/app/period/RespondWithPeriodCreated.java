package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;

public class RespondWithPeriodCreated {
    public void respond(@PathVariable("sheetId") String sheetId, @Val PeriodResponse period, PeriodRepository periods,
            ObjectResponse<ResponseEntity<PeriodResponse>> response) {
        response.send(new ResponseEntity<>(period.withAdded(periods.added(sheetId.trim(), period.name())), HttpStatus.CREATED));
    }
}

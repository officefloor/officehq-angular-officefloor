package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the pool just added (no members yet). */
public class RespondWithPoolCreated {
    public void respond(@Parameter ValidPool pool, ObjectResponse<ResponseEntity<PoolResponse>> response) {
        response.send(new ResponseEntity<>(new PoolResponse(pool.name(), List.of()), HttpStatus.CREATED));
    }
}

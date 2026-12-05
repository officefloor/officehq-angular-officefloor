package net.officefloor.hq.app.pool;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the pool name, trimmed; refuses a blank one. */
public class ValidatePool {
    public void validate(@RequestBody(required = false) PoolRequest request, Out<ValidPool> body)
            throws InvalidPoolException {
        String t = request == null || request.name() == null ? "" : request.name().trim();
        if (t.isEmpty()) throw new InvalidPoolException("A pool name cannot be blank.");
        if (t.length() > 200) throw new InvalidPoolException("A pool name is at most 200 characters.");
        body.set(new ValidPool(t));
    }
}

package net.officefloor.hq.app.pool;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the pool and refuse a blank name before anything is loaded or written. */
public class ValidatePool {

    public void validate(@RequestBody PoolRequest request, Out<NewPool> body) throws InvalidPoolException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidPoolException("Give the pool a name.");
        }
        if (name.length() > 255) {
            throw new InvalidPoolException("A pool name is at most 255 characters.");
        }
        body.set(new NewPool(name));
    }
}

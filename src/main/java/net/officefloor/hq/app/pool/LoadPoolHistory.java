package net.officefloor.hq.app.pool;

import net.officefloor.hq.app.asof.AsOfView;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

public class LoadPoolHistory {
    public void load(@PathVariable("sheetId") String sheetId, PoolHistory history,
            @RequestParam(name = AsOfView.PARAM, required = false) String asOf,
            @RequestParam(name = AsOfView.PREVIEW, required = false) String preview, Out<PoolHistoryResponse> out) {
        out.set(new PoolHistoryResponse(history.history(sheetId.trim(), asOf, preview)));
    }
}

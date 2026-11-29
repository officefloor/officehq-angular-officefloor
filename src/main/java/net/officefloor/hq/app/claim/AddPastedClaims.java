package net.officefloor.hq.app.claim;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Adds a draft claim per checked line, in the order pasted, in the one transaction. */
public class AddPastedClaims {
    public void add(@Val ValidPaste request, ClaimRepository claims, Out<PastedClaims> added) {
        List<Claim> list = new ArrayList<>();
        for (var line : request.lines()) {
            var c = line.claim();
            var claim = claims.insert(c.sheetId(), line.person().id(), c.amount(), line.date(), c.note(), c.user(), null, c.ref(), null);
            claims.log(claim, c.user());
            list.add(claim);
        }
        added.set(new PastedClaims(List.copyOf(list)));
    }
}

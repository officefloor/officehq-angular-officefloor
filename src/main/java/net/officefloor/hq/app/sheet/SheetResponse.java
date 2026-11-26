package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.List;

/** What a loaded sheet holds. Later features add their collections here. */
public record SheetResponse(String id, String today, List<PersonResponse> people, String claimedTotal) {

    /** The sheet as the store holds it now. */
    static SheetResponse of(String id, SheetStore store) {
        List<PersonResponse> people = store.people(id);
        BigDecimal total = people.stream().map(p -> new BigDecimal(p.claimed()))
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        return new SheetResponse(id, store.today(id).toString(), people, total.toPlainString());
    }
}

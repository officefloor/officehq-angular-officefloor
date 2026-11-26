package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * What a loaded sheet holds. Later features add their collections here. dueTotal adds up the people's
 * dueTotal, skipping those with none.
 */
public record SheetResponse(String id, String today, List<PersonResponse> people, String claimedTotal,
        List<RateResponse> rates, String dueTotal) {

    /** The sheet as the store holds it now. */
    static SheetResponse of(String id, SheetStore store) {
        Map<String, BigDecimal> rates = store.rates(id);
        List<PersonResponse> people = store.people(id, rates);
        BigDecimal total = people.stream().map(p -> new BigDecimal(p.claimed()))
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        BigDecimal due = people.stream().filter(p -> p.dueTotal() != null).map(p -> new BigDecimal(p.dueTotal()))
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        List<RateResponse> rateList = rates.entrySet().stream()
                .map(e -> new RateResponse(e.getKey(), e.getValue().toPlainString())).toList();
        return new SheetResponse(id, store.today(id).toString(), people, total.toPlainString(), rateList,
                due.toPlainString());
    }
}

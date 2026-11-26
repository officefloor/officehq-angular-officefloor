package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * What a loaded sheet holds. Later features add their collections here. dueTotal adds up the people's
 * dueTotal, skipping those with none. rates holds each grade's rate in force on the sheet's today;
 * rateList holds every rate with its from-date.
 */
public record SheetResponse(String id, String today, List<PersonResponse> people, String claimedTotal,
        List<RateResponse> rates, String dueTotal, List<RateResponse> rateList) {

    /** The sheet as the store holds it now. */
    static SheetResponse of(String id, SheetStore store) {
        RateTable rates = store.rates(id);
        LocalDate today = store.today(id);
        List<PersonResponse> people = store.people(id, rates, today);
        BigDecimal total = people.stream().map(p -> new BigDecimal(p.claimed()))
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        BigDecimal due = people.stream().filter(p -> p.dueTotal() != null).map(p -> new BigDecimal(p.dueTotal()))
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        return new SheetResponse(id, today.toString(), people, total.toPlainString(), rates.inForce(today),
                due.toPlainString(), rates.all());
    }
}

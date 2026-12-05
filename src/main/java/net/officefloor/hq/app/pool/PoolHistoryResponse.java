package net.officefloor.hq.app.pool;

import java.util.List;

/**
 * A period's pools as they stood at the end of its to-date (the sheet's today then being that day), or, once the
 * period is closed or soft-closed, as they stood at that moment ({@code frozen}): the period's name and to-date
 * (yyyy-mm-dd), the day the cuts are taken on (the to-date, or the sheet's today when it was closed), the pot then
 * with two decimals ("" for none), the pools and their members then, the ids of the people retired then and of those
 * with a hold covering that day.
 */
public record PoolHistoryResponse(String period, String to, String pot, List<PoolResponse> pools,
        List<String> retired, List<String> held, String day, boolean frozen) {
}

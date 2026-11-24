package net.officefloor.hq.app.period;

import java.util.List;

/** How many periods a generate made, and their ids. */
public record GeneratePeriodsResult(int made, List<Long> ids) {

    public GeneratePeriodsResult(int made) {
        this(made, List.of());
    }
}

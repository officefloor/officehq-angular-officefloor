package net.officefloor.hq.app.crew;

import net.officefloor.plugin.variable.Val;

/** Stores the new crew. */
public class SaveCrew {
    public void save(@Val ValidCrew crew, CrewRepository repository) {
        repository.add(crew.sheetId(), crew.name(), crew.leadId(), crew.user());
    }
}

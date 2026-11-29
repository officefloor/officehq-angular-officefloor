package net.officefloor.hq.app.crew;

import net.officefloor.plugin.variable.Val;

/** Stores the new crew member. */
public class SaveCrewMember {
    public void save(@Val ValidCrewMember member, CrewRepository repository) {
        repository.addMember(member.crewId(), member.personId(), member.user());
    }
}

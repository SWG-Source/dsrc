package script.outpost.systems;

import script.obj_id;
import script.library.outpost_release;
import script.library.outpost_systems_combat;

/** Adds cues to the existing creature without replacing its AI. */
public class lair extends script.base_script
{
    private int transition(obj_id self, boolean entering) throws InterruptedException
    {
        String id = getStringObjVar(self, "outpost.systems.encounterId");
        if (outpost_release.has(id, "galaxy.encounter/1")
            && outpost_release.require(id, "galaxy.encounter/1").fingerprint
                .equals(getStringObjVar(self, "outpost.systems.encounterPin")))
            outpost_systems_combat.encounter(id, self, entering);
        return SCRIPT_CONTINUE;
    }

    public int OnEnteredCombat(obj_id self) throws InterruptedException
    {
        return transition(self, true);
    }

    public int OnExitedCombat(obj_id self) throws InterruptedException
    {
        return transition(self, false);
    }
}

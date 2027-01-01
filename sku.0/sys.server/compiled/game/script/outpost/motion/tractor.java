package script.outpost.motion;

import script.dictionary;
import script.obj_id;
import script.library.outpost_motion_orbit;
import script.library.outpost_release.Entry;

/** Companion to space_mining.mining_asteroid_dynamic, whose tractor
 * branch leaves movement unchanged. Never attach to a mining chunk. */
public final class tractor extends motion_gate
{
    public int OnShipWasHit(obj_id self, obj_id attacker, int weaponIndex, boolean isMissile,
        int missileType, int chassisSlot, boolean isPlayerAutoTurret, float x, float y, float z)
        throws InterruptedException
    {
        if (isMissile || isPlayerAutoTurret)
            return SCRIPT_CONTINUE;
        try
        {
            Entry e = active(self, "M491");
            if (e != null)
                outpost_motion_orbit.tractorHit(e.id, self, attacker, weaponIndex);
        }
        catch (IllegalArgumentException | IllegalStateException failure)
        {
            held(self, "M491", failure);
        }
        return SCRIPT_CONTINUE;
    }

    public int outpostMotionTugs(obj_id self, dictionary data) throws InterruptedException
    {
        try
        {
            Entry e = active(self, "M491");
            if (e != null && data != null)
                outpost_motion_orbit.flushTugs(e.id, self, data.getString("sample"));
        }
        catch (IllegalArgumentException | IllegalStateException failure)
        {
            held(self, "M491", failure);
        }
        return SCRIPT_CONTINUE;
    }
}

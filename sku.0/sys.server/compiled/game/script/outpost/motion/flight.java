package script.outpost.motion;

import script.modifiable_float;
import script.modifiable_int;
import script.obj_id;
import script.library.outpost_motion_flight;
import script.library.outpost_release.Entry;

/** These methods run synchronously from the authoritative ship during
 * flight updates. There are no player commands or queued flight requests. */
public final class flight extends motion_gate
{
    public int outpostFoils(obj_id self, int interruptions, int station, float maximum, float elapsed,
        modifiable_float cap, modifiable_int permission) throws InterruptedException
    {
        try
        {
            Entry entry = active(self, "M420");
            if (entry == null)
                return SCRIPT_OVERRIDE;
            outpost_motion_flight.Station result = outpost_motion_flight.actuate(entry.id, self, station,
                maximum, elapsed, interruptions);
            if (result.limits.frame != getServerFrame())
                return SCRIPT_OVERRIDE;
            cap.set((float)result.limits.metresPerSecond);
            permission.set(result.mayFire ? 1 : 0);
            return SCRIPT_CONTINUE;
        }
        catch (IllegalArgumentException | IllegalStateException e)
        {
            held(self, "M420", e);
            return SCRIPT_OVERRIDE;
        }
    }

    public int outpostTurnRate(obj_id self, int reset, float maximum, float yaw, float pitch, float elapsed,
        modifiable_float rate) throws InterruptedException
    {
        try
        {
            Entry entry = active(self, "M433");
            if (entry == null)
                return SCRIPT_OVERRIDE;
            rate.set(outpost_motion_flight.turnRate(entry.id, self, maximum, yaw, pitch, elapsed, reset != 0));
            return SCRIPT_CONTINUE;
        }
        catch (IllegalArgumentException | IllegalStateException e)
        {
            held(self, "M433", e);
            return SCRIPT_OVERRIDE;
        }
    }
}

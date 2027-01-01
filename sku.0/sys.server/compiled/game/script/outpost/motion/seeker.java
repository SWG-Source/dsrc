package script.outpost.motion;

import script.obj_id;
import script.library.outpost_motion_seeker;

/** Host-local bridge. ScriptParams supplies self and a fresh native reply buffer. */
public final class seeker extends outpost_motion_seeker
{
    public int OnMadeAuthoritative(obj_id self) throws InterruptedException
    {
        clearTracks(self);
        return SCRIPT_CONTINUE;
    }

    public int OnDetach(obj_id self) throws InterruptedException
    {
        clearTracks(self);
        return SCRIPT_CONTINUE;
    }

    public int outpostSeekerSlot(obj_id self, int[] reply, int slot) throws InterruptedException
    {
        try
        {
            selectedLauncher(self, reply, slot);
            return SCRIPT_CONTINUE;
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException held)
        {
            motion_gate.held(self, "M432", held);
            return SCRIPT_OVERRIDE;
        }
    }

    public int outpostSeekerBegin(obj_id self, int[] reply, String serial, String epoch, int missile,
        obj_id source, obj_id target, obj_id operator, int slot, int type) throws InterruptedException
    {
        try
        {
            beginFlight(self, reply, serial, epoch, missile, source, target, operator, slot, type);
            return SCRIPT_CONTINUE;
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException held)
        {
            motion_gate.held(self, "M432", held);
            return SCRIPT_OVERRIDE;
        }
    }

    public int outpostSeekerSteer(obj_id self, int[] reply, String serial, String epoch, int missile,
        obj_id source, obj_id target, float x, float y, float z, int from)
        throws InterruptedException
    {
        try
        {
            steerFlight(self, reply, serial, epoch, missile, source, target, x, y, z, from);
            return SCRIPT_CONTINUE;
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException held)
        {
            motion_gate.held(self, "M432", held);
            return SCRIPT_OVERRIDE;
        }
    }

    public int outpostSeekerSample(obj_id self, int[] reply, String serial, String epoch, int missile,
        obj_id source, obj_id target, float x, float y, float z, boolean pathClear, int through)
        throws InterruptedException
    {
        try
        {
            observeFlight(self, reply, serial, epoch, missile, source, target, x, y, z, pathClear, through);
            return SCRIPT_CONTINUE;
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException held)
        {
            motion_gate.held(self, "M432", held);
            return SCRIPT_OVERRIDE;
        }
    }

    public int outpostSeekerRetire(obj_id self, int[] reply, String serial, String epoch, int missile,
        obj_id source, obj_id target) throws InterruptedException
    {
        try
        {
            endFlight(self, reply, serial, epoch, missile, source, target);
            return SCRIPT_CONTINUE;
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException held)
        {
            motion_gate.held(self, "M432", held);
            return SCRIPT_OVERRIDE;
        }
    }
}

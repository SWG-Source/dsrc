package script.outpost.motion;

import script.dictionary;
import script.obj_id;
import script.library.outpost_motion_flak;

/** Signed server bridge. A startup callback can only re-read the existing host. */
public final class flak extends outpost_motion_flak
{
    private int register(obj_id self, boolean entering) throws InterruptedException
    {
        try
        {
            if (!isIdValid(self) || !self.isAuthoritative()) return SCRIPT_CONTINUE;
            unbindGuard(self);
            if (entering && !isInWorld(self))
            {
                messageTo(self, "outpostFlakReady", null, 0.0f, false);
                return SCRIPT_CONTINUE;
            }
            bindGuard(self);
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException held)
        {
            motion_gate.held(self, "M442", held);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnAttach(obj_id self) throws InterruptedException { return register(self, true); }
    public int OnAddedToWorld(obj_id self) throws InterruptedException { return register(self, true); }
    public int OnInitialize(obj_id self) throws InterruptedException { return register(self, true); }
    public int OnMadeAuthoritative(obj_id self) throws InterruptedException { return register(self, true); }
    public int outpostFlakReady(obj_id self, dictionary ignored) throws InterruptedException { return register(self, false); }

    public int OnDestroy(obj_id self) throws InterruptedException
    {
        unbindGuard(self);
        return SCRIPT_CONTINUE;
    }

    public int OnDetach(obj_id self) throws InterruptedException
    {
        unbindGuard(self);
        return SCRIPT_CONTINUE;
    }

    public int outpostFlakWatch(obj_id self, int[] reply, String serial, String epoch, int missile,
        obj_id source, obj_id target, int slot, int range, boolean coordinating) throws InterruptedException
    {
        try
        {
            guardLaunch(self, reply, serial, epoch, missile, source, target, slot, range, coordinating);
            return SCRIPT_CONTINUE;
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException held)
        {
            motion_gate.held(self, "M442", held);
            return SCRIPT_OVERRIDE;
        }
    }

    public int outpostFlakContact(obj_id self, int[] reply, String serial, String epoch, int missile,
        obj_id source, obj_id target, int slot, int range, int elapsed, float x, float y, float z)
        throws InterruptedException
    {
        try
        {
            guardContact(self, reply, serial, epoch, missile, source, target, slot, range, elapsed, x, y, z);
            return SCRIPT_CONTINUE;
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException held)
        {
            motion_gate.held(self, "M442", held);
            return SCRIPT_OVERRIDE;
        }
    }

    public int outpostFlakResolve(obj_id self, int[] reply, String serial, String epoch, int missile,
        obj_id source, obj_id target, int through, int impact, int horizon, String contacts, obj_id winner)
        throws InterruptedException
    {
        try
        {
            arbitrate(self, reply, serial, epoch, missile, source, target, through, impact, horizon, contacts, winner);
            return SCRIPT_CONTINUE;
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException held)
        {
            motion_gate.held(self, "M442", held);
            return SCRIPT_OVERRIDE;
        }
    }

    public int outpostFlakRemoved(obj_id self, int[] reply, String serial, String epoch, int missile,
        obj_id source, obj_id target, int outcome, int event, boolean dispatched, String retirement)
        throws InterruptedException
    {
        try
        {
            removed(self, reply, serial, epoch, missile, source, target, outcome, event, dispatched, retirement);
            return SCRIPT_CONTINUE;
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException held)
        {
            motion_gate.held(self, "M442", held);
            return SCRIPT_OVERRIDE;
        }
    }
}

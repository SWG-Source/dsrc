package script.outpost.motion;

import script.dictionary;
import script.modifiable_int;
import script.obj_id;
import script.library.outpost_motion_cannon;

/** Server-owned direct-fire station. Only the native flight owner supplies
 * observations and real projectile segments. No client command grants a hit. */
public final class cannon extends outpost_motion_cannon
{
    private int install(obj_id self, boolean entering) throws InterruptedException
    {
        try
        {
            if (!isIdValid(self) || !self.isAuthoritative())
                return SCRIPT_CONTINUE;
            if (entering && !isInWorld(self))
            {
                messageTo(self, "outpostCannonReady", null, 0.0f, false);
                return SCRIPT_CONTINUE;
            }
            registerCannon(self, true);
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException why)
        {
            motion_gate.held(self, "M431", why);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnAttach(obj_id self) throws InterruptedException { return install(self, true); }
    public int OnInitialize(obj_id self) throws InterruptedException { return install(self, true); }
    public int OnMadeAuthoritative(obj_id self) throws InterruptedException { return install(self, true); }
    public int outpostCannonReady(obj_id self, dictionary ignored) throws InterruptedException
    {
        return install(self, false);
    }

    public int OnDetach(obj_id self) throws InterruptedException
    {
        registerCannon(self, false);
        return SCRIPT_CONTINUE;
    }

    public int outpostCannonFrame(obj_id self, int[] reply, obj_id target, int reset, int station)
        throws InterruptedException
    {
        if (reply == null || reply.length != 6)
            return SCRIPT_OVERRIDE;
        try
        {
            Aim aim = pilotSolution(self, target, reset, station);
            long left = aim == null ? 0 : aim.expiresAtMs - System.currentTimeMillis();
            reply[1] = 0;
            if (aim != null && left > 0 && left <= Integer.MAX_VALUE)
            {
                reply[1] = (int)left;
                reply[2] = aim.weaponCrc;
                reply[3] = Float.floatToIntBits(aim.leadPoint.x);
                reply[4] = Float.floatToIntBits(aim.leadPoint.y);
                reply[5] = Float.floatToIntBits(aim.leadPoint.z);
            }
            reply[0] = 431;
            return SCRIPT_CONTINUE;
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException why)
        {
            motion_gate.held(self, "M431", why);
            return SCRIPT_OVERRIDE;
        }
    }

    public int outpostCannonFired(obj_id self, int serial, int station, float[] launch,
        modifiable_int receipt) throws InterruptedException
    {
        try
        {
            confirmedShot(self, serial, station, launch);
            receipt.set(431);
            return SCRIPT_CONTINUE;
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException why)
        {
            motion_gate.held(self, "M431", why);
            return SCRIPT_OVERRIDE;
        }
    }

    public int outpostCannonSweep(obj_id self, int serial, obj_id[] bodies, float[] segment,
        modifiable_int pick) throws InterruptedException
    {
        try
        {
            pick.set(confirmedSweep(self, serial, bodies, segment));
            return SCRIPT_CONTINUE;
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException why)
        {
            motion_gate.held(self, "M431", why);
            return SCRIPT_OVERRIDE;
        }
    }
}

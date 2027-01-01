package script.outpost.motion;

import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_motion_crew;
import script.library.outpost_release.Entry;

/** Register physical riders or complete an already authorized relief.
 * This companion grants no title, steering input or weapon commands. */
public final class walker extends motion_gate
{
    private static final int CHECK = menu_info_types.SERVER_MENU38;

    private static boolean crew(obj_id self, obj_id actor)
    {
        return isIdValid(actor) && (actor.equals(getRiderId(self)) || self.equals(getMountId(actor))
            || (actor.equals(getMaster(self)) && atConsole(actor, self)));
    }

    private static int arm(obj_id self, dictionary data, boolean tick) throws InterruptedException
    {
        try
        {
            Entry e = active(self, "M377");
            if (e != null && (!tick || delivered(self, e, data))
                && deadline(self, e, outpost_motion_crew.closesAt(e.id, self), "outpostWalkerDeadline"))
            {
                obj_id driver = getRiderId(self);
                boolean done = outpost_motion_crew.closeWhenDue(e.id, self);
                if (tick && isIdValid(driver))
                    tell(driver, done ? "Assault closed. Both crew are clear."
                        : "Assault closed. Keep the walker stopped and retry the crew exit.");
            }
        }
        catch (IllegalArgumentException | IllegalStateException failure)
        {
            held(self, "M377", failure);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnAttach(obj_id self) throws InterruptedException { return arm(self, null, false); }
    public int OnInitialize(obj_id self) throws InterruptedException { return arm(self, null, false); }
    public int OnAddedToWorld(obj_id self) throws InterruptedException { return arm(self, null, false); }
    public int outpostWalkerDeadline(obj_id self, dictionary data) throws InterruptedException
    {
        return arm(self, data, true);
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        try
        {
            Entry e = active(self, "M377");
            if (e == null || !crew(self, player))
                return SCRIPT_CONTINUE;
            long end = outpost_motion_crew.closesAt(e.id, self);
            if (System.currentTimeMillis() >= end)
                offerMenu(e, self, player, menu, CHECK, "Retry crew exit");
            else if (player.equals(getRiderId(self)))
                offerMenu(e, self, player, menu, CHECK, "Confirm walker crew");
        }
        catch (IllegalArgumentException | IllegalStateException failure)
        {
            held(self, "M377", failure);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != CHECK)
            return SCRIPT_CONTINUE;
        try
        {
            Entry e = active(self, "M377");
            if (e == null || !crew(self, player) || !chose(e, self, player, item))
                return SCRIPT_CONTINUE;
            if (deadline(self, e, outpost_motion_crew.closesAt(e.id, self), "outpostWalkerDeadline"))
                tell(player, outpost_motion_crew.closeWhenDue(e.id, self)
                    ? "Crew clear. The walker is closed." : "Exit held. Check both crew and the ground nearby.");
            else if (player.equals(getRiderId(self)))
            {
                boolean confirmed = outpost_motion_crew.muster(e.id, self)
                    || outpost_motion_crew.confirmDriver(e.id, self, player)
                    || outpost_motion_crew.control(e.id, self, player, true);
                tell(player, confirmed ? "Driver confirmed for the assault."
                    : "Check the assault window, rider slots and ownership before taking control.");
            }
        }
        catch (IllegalArgumentException | IllegalStateException failure)
        {
            held(self, "M377", failure);
            tell(player, "Walker held for a crew check.");
        }
        return SCRIPT_CONTINUE;
    }
}

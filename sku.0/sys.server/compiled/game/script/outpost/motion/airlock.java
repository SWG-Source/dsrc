package script.outpost.motion;

import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_motion_dock;
import script.library.outpost_release.Entry;
import script.library.space_transition;

/** The alignment readout never begins a crossing or opens a portal. */
public final class airlock extends motion_gate
{
    private static final int CHECK = menu_info_types.SERVER_MENU35;

    private static int recover(obj_id self) throws InterruptedException
    {
        try
        {
            Entry e = active(self,"M424");
            if (e != null) outpost_motion_dock.recoverAirlock(e.id,self);
        }
        catch (IllegalArgumentException | IllegalStateException ex) { held(self,"M424",ex); }
        return SCRIPT_CONTINUE;
    }

    public int OnInitialize(obj_id self) throws InterruptedException { return recover(self); }
    public int OnMadeAuthoritative(obj_id self) throws InterruptedException { return recover(self); }
    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException { return recover(self); }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        try
        {
            Entry e = active(self,"M424");
            if (e == null || !isSpaceScene() || !atConsole(player,self)) return SCRIPT_CONTINUE;
            obj_id cell = getContainedBy(self);
            if (!isIdValid(cell) || !cell.equals(getLocation(self).cell) || !cell.equals(getContainedBy(player)))
                return SCRIPT_CONTINUE;
            obj_id ship = space_transition.getContainingShip(self);
            if (isIdValid(ship) && player.equals(getOwner(ship)))
                offerMenu(e,self,player,menu,CHECK,"Check airlock alignment");
        }
        catch (IllegalArgumentException | IllegalStateException ex) { held(self,"M424",ex); }
        return SCRIPT_CONTINUE;
    }

    private static String report(String phase)
    {
        switch (phase)
        {
            case "aligned": return "Airlocks aligned for this reading. Boarding still requires both ships' approval.";
            case "blocked": return "Clear the return point beside your airlock.";
            case "unpaired": return "The other airlock is unavailable. Check both ships and their markers.";
            case "crossing": return "A boarding transfer is in progress. Keep the hulls aligned.";
            case "recover": return "Crossing held. Return to the original departure point and check again.";
            case "returned": return "Return confirmed in the departure cabin. The interrupted crossing is closed.";
            case "occupied": return "Resolve the previous boarding transfer before using this airlock.";
            default: return "Hold boarding. Check the gap, facing and arrival clearance.";
        }
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != CHECK) return SCRIPT_CONTINUE;
        try
        {
            Entry e = active(self,"M424");
            if (e != null && chose(e,self,player,item))
                tell(player,report(outpost_motion_dock.inspectAirlock(e.id,self,player)));
        }
        catch (IllegalArgumentException | IllegalStateException ex)
        {
            tell(player,"Airlock unavailable. Stand by your departure marker out of combat and check the route.");
        }
        return SCRIPT_CONTINUE;
    }
}

package script.outpost.motion;

import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_motion_orbit;
import script.library.outpost_motion_orbit.Corridor;
import script.library.outpost_release.Entry;
import script.library.space_utils;

/** One forward-looking cabin reading. No destination or contact data
 * comes from the requesting player and no reservation is created. */
public final class course extends motion_gate
{
    private static final int SCAN = menu_info_types.SERVER_MENU36;

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        try
        {
            Entry e = active(self,"M492");
            if (e == null || !isSpaceScene() || !atConsole(player,self) ||
                !hasObjVar(self,"outpost.motion.courseShip")) return SCRIPT_CONTINUE;
            obj_id ship = getObjIdObjVar(self,"outpost.motion.courseShip");
            obj_id cell = getContainedBy(self);
            if (!isIdValid(ship) || !ship.isLoaded() || !ship.isAuthoritative() ||
                !space_utils.isShip(ship) || !space_utils.isShipWithInterior(ship) || !isIdValid(cell) ||
                !ship.equals(getContainedBy(cell)) || !cell.equals(getContainedBy(player))) return SCRIPT_CONTINUE;
            obj_id pilot = getShipPilot(ship), group = getGroupObject(player);
            if (isIdValid(pilot) && (player.equals(getOwner(ship)) ||
                (isIdValid(group) && group.equals(getGroupObject(pilot)))))
                offerMenu(e,self,player,menu,SCAN,"Scan ahead for debris");
        }
        catch (IllegalArgumentException | IllegalStateException ex) { held(self,"M492",ex); }
        return SCRIPT_CONTINUE;
    }

    private static String duration(long millis)
    {
        if (millis == 0) return "0 s";
        return millis % 1000 == 0 ? millis / 1000 + " s" : millis + " ms";
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != SCAN) return SCRIPT_CONTINUE;
        try
        {
            Entry e = active(self,"M492");
            if (e == null || !chose(e,self,player,item)) return SCRIPT_CONTINUE;
            Corridor reading = outpost_motion_orbit.scanAhead(e.id,self,player);
            String result;
            if (reading.clear)
                result = "No listed debris crosses the forward path over " + duration(reading.flightMillis) + ".";
            else if (reading.secondsToContact == 0)
                result = "A listed fragment already overlaps the ship's clearance zone.";
            else
                result = "Projected debris contact within " +
                    duration((long)Math.ceil(reading.secondsToContact*1000)) + ".";
            tell(player,result + " Straight ahead at current speed. No jump reserved.");
        }
        catch (IllegalArgumentException | IllegalStateException ex)
        {
            tell(player,"Scan unavailable. Check the pilot, forward speed, course and debris roster.");
        }
        return SCRIPT_CONTINUE;
    }
}

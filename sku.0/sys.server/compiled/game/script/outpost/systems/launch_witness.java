package script.outpost.systems;

import script.dictionary;
import script.obj_id;
import script.library.outpost_social_bay;

/** Attached only to the enrolled, reserved departure's ship. Never trusts a caller's location. */
public final class launch_witness extends script.base_script
{
    private static String entry(obj_id ship)
    {
        String path = "outpost.social.flight";
        if (!hasObjVar(ship, path)) return null;
        String[] state = getStringArrayObjVar(ship, path);
        return state != null && state.length == 9 ? state[0] : null;
    }

    private static int report(obj_id ship) throws InterruptedException
    {
        String id = entry(ship);
        if (id != null)
            try { outpost_social_bay.reportArrival(id, ship); }
            catch (IllegalArgumentException | IllegalStateException ignored) { /* keep a stale dispatch held */ }
        return SCRIPT_CONTINUE;
    }

    public int OnInitialize(obj_id self) throws InterruptedException { return report(self); }
    public int OnAddedToWorld(obj_id self) throws InterruptedException { return report(self); }
    public int outpostProbeArrival(obj_id self, dictionary ignored) throws InterruptedException { return report(self); }

    public int outpostShipSettled(obj_id self, dictionary params) throws InterruptedException
    {
        String id = entry(self);
        if (id != null && params != null)
            try { outpost_social_bay.acknowledgeShip(id, self, params); }
            catch (IllegalArgumentException | IllegalStateException ignored) { /* preserve the pending proof */ }
        return SCRIPT_CONTINUE;
    }
}

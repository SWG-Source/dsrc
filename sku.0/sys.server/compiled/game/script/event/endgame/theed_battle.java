package script.event.endgame;

import script.library.factions;
import script.library.holiday;
import script.library.space_transition;
import script.location;
import script.obj_id;
import script.region;

public class theed_battle extends script.base_script
{
    public static String currentReplay()
    {
        if (!holiday.isEndgameRestartStage())
        {
            return null;
        }
        obj_id state = holiday.getEndgameStateObject();
        if (!isIdValid(state))
        {
            return null;
        }
        if (hasObjVar(state, holiday.ENDGAME_REPLAY_ID_OBJVAR))
        {
            return getStringObjVar(state, holiday.ENDGAME_REPLAY_ID_OBJVAR);
        }
        // A running replay from an older build only has the original freeze timestamp.
        return hasObjVar(state, holiday.ENDGAME_FREEZE_TIME_OBJVAR)
                ? "legacy:" + getIntObjVar(state, holiday.ENDGAME_FREEZE_TIME_OBJVAR) : null;
    }

    public static boolean inTheed(location here)
    {
        if (here == null || !"naboo".equals(here.area))
        {
            return false;
        }
        // RegionMaster tests the named city footprint on X/Z, independent of altitude.
        region[] regions = getRegionsAtPoint(here);
        if (regions != null)
        {
            for (region r : regions)
            {
                if (r != null && "@naboo_region_names:theed".equals(r.getName()))
                {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isRecipient(obj_id player) throws InterruptedException
    {
        if (!isPlayerConnected(player) || (!factions.isImperial(player) && !factions.isRebel(player)))
        {
            return false;
        }
        obj_id ship = space_transition.getContainingShip(player);
        return inTheed(getWorldLocation(isIdValid(ship) ? ship : player));
    }
}

package script.event.emp_day;

import script.library.factions;
import script.library.holiday;
import script.obj_id;

public final class sign_eligibility extends script.base_script
{
    public static boolean canUseEmpireDaySign(obj_id player, int side, String starter, String collection) throws InterruptedException
    {
        if (factions.isImperial(player))
        {
            return side == holiday.IMPERIAL_PLAYER;
        }
        if (factions.isRebel(player))
        {
            return side == holiday.REBEL_PLAYER;
        }
        String allegiance = side == holiday.IMPERIAL_PLAYER ? holiday.PLANET_VAR_PLAYER_FACTION_IMP : holiday.PLANET_VAR_PLAYER_FACTION_REB;
        if (hasObjVar(player, holiday.PLAYER_EMPIRE_DAY_NEUTRAL + allegiance))
        {
            return true;
        }
        // Factioned participants never needed a neutral enrollment flag. Continue
        // only their unfinished activity. The sign also checks its buff and prerequisites.
        String otherSide = side == holiday.IMPERIAL_PLAYER ? holiday.PLANET_VAR_PLAYER_FACTION_REB : holiday.PLANET_VAR_PLAYER_FACTION_IMP;
        return !hasObjVar(player, holiday.PLAYER_EMPIRE_DAY_NEUTRAL + otherSide)
                && getCollectionSlotValue(player, starter) > 0 && !hasCompletedCollection(player, collection);
    }
}

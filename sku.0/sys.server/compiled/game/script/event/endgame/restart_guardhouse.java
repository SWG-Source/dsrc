package script.event.endgame;

import script.library.holiday;
import script.library.player_structure;
import script.obj_id;

public class restart_guardhouse extends script.base_script
{
    // The event manager unloads the building before its two cells. Return
    // occupants through the normal building exit while both are still live.
    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException
    {
        if (!isIdValid(holiday.getEndgameStateObject()) || holiday.isUniverseEventRunning("eow_restart_layout"))
        {
            return SCRIPT_CONTINUE;
        }
        obj_id[] players = player_structure.getPlayersInBuilding(self);
        if (players != null)
        {
            for (obj_id player : players)
            {
                if (player.isAuthoritative() && self.equals(getTopMostContainer(player)))
                {
                    expelFromBuilding(player);
                }
            }
        }
        return SCRIPT_CONTINUE;
    }
}

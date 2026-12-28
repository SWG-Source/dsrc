package script.event.endgame;

import script.library.holiday;
import script.library.player_structure;
import script.obj_id;

import java.util.LinkedHashSet;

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
        if (!isIdValid(self) || !player_structure.isBuilding(self))
        {
            return SCRIPT_CONTINUE;
        }
        obj_id[] cells = getCellIds(self);
        if (cells == null)
        {
            return SCRIPT_CONTINUE;
        }
        // A listed cell can already be unavailable. Snapshot the other rooms
        // before moving anyone, counting each occupant only once.
        LinkedHashSet<obj_id> players = new LinkedHashSet<>();
        for (obj_id cell : cells)
        {
            obj_id[] occupants = isIdValid(cell) ? getContents(cell) : null;
            if (occupants == null)
            {
                continue;
            }
            for (obj_id occupant : occupants)
            {
                if (isIdValid(occupant) && isPlayer(occupant))
                {
                    players.add(occupant);
                }
            }
        }
        for (obj_id player : players)
        {
            if (isIdValid(player) && player.isAuthoritative() && self.equals(getTopMostContainer(player)))
            {
                expelFromBuilding(player);
            }
        }
        return SCRIPT_CONTINUE;
    }
}

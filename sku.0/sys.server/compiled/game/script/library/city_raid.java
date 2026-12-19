package script.library;

import script.obj_id;
import script.string_id;

public class city_raid extends script.base_script
{
    public static void announceStart(obj_id controller, String cityTable, String raidTable) throws InterruptedException
    {
        int row = getIntObjVar(controller, "auto_invasion.reference_number");
        string_id city = utils.unpackString(dataTableGetString(cityTable, row, "CITY"));
        string_id attacker = utils.unpackString(dataTableGetString(raidTable, 0, "ATTACKER"));
        if (city == null || attacker == null)
        {
            return;
        }
        String planet = localize(new string_id("planet_n", getLocation(controller).area));
        String message = localize(attacker) + " raid - " + localize(city) + " (" + planet + ")";
        // The parity client strips this broadcast marker and routes the text to its GCW channel.
        chatSendToRoom(getGameChatCode() + "." + getGalaxyName() + ".system", "[GCW BASE] " + message, null);
    }
}

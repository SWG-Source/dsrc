package script.library;

import script.dictionary;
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

    // Older timers can outlive a cleared wave, even into a later raid with the same wave number.
    private static final String LAST_SPAWN = "cityRaid.lastSpawn";

    public static void armWaveTimeout(obj_id controller, obj_id lastSpawn, int seconds) throws InterruptedException
    {
        utils.setScriptVar(controller, LAST_SPAWN, lastSpawn.getValue());
        dictionary timer = new dictionary();
        timer.put("lastSpawn", lastSpawn.getValue());
        messageTo(controller, "waveTimeLimitCheck", timer, seconds, false);
    }

    public static boolean invaderGone(obj_id controller, dictionary params) throws InterruptedException
    {
        String slot = "auto_invasion.spawn" + params.getInt("myNumber");
        obj_id tracked = getObjIdObjVar(controller, slot);
        // Compare identities even when the destroyed object is no longer loaded.
        if (tracked == null || tracked.getValue() != params.getLong("deadGuy"))
        {
            return false;
        }
        removeObjVar(controller, slot);
        if (getIntObjVar(controller, "auto_invasion.invasion_active") != 1 ||
            getIntObjVar(controller, "auto_invasion.done_spawning") != 1)
        {
            return false;
        }
        int nextSlot = getIntObjVar(controller, "auto_invasion.spawn_number");
        for (int i = 1; i < nextSlot; i++)
        {
            if (hasObjVar(controller, "auto_invasion.spawn" + i))
            {
                return false;
            }
        }
        utils.removeScriptVar(controller, LAST_SPAWN);
        return true;
    }

    public static boolean expireWave(obj_id controller, dictionary timer) throws InterruptedException
    {
        if (getIntObjVar(controller, "auto_invasion.invasion_active") != 1 ||
            getIntObjVar(controller, "auto_invasion.done_spawning") != 1 ||
            !utils.hasScriptVar(controller, LAST_SPAWN) ||
            utils.getLongScriptVar(controller, LAST_SPAWN) != timer.getLong("lastSpawn"))
        {
            return false;
        }
        int nextSlot = getIntObjVar(controller, "auto_invasion.spawn_number");
        boolean pending = false;
        for (int i = 1; i < nextSlot; i++)
        {
            String slot = "auto_invasion.spawn" + i;
            obj_id spawn = getObjIdObjVar(controller, slot);
            if (isIdValid(spawn))
            {
                // A remote invader may not be visible here. Only release its slot on
                // destruction or failed delivery. goDie leaves lootable corpses intact.
                dictionary request = new dictionary();
                request.put("myNumber", i);
                request.put("deadGuy", spawn.getValue());
                if (messageTo(spawn, "goDie", request, 1, false, controller, "invaderDied"))
                {
                    pending = true;
                    continue;
                }
            }
            removeObjVar(controller, slot);
        }
        if (pending)
        {
            // Destruction normally advances the wave. Recheck if a callback is lost.
            messageTo(controller, "waveTimeLimitCheck", timer, Math.max(1, getIntObjVar(controller, "auto_invasion.spawn_delay")), false);
            return false;
        }
        utils.removeScriptVar(controller, LAST_SPAWN);
        return true;
    }
}

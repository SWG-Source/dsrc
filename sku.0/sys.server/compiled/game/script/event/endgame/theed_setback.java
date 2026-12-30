package script.event.endgame;

import script.dictionary;
import script.library.prose;
import script.library.utils;
import script.obj_id;
import script.string_id;

public class theed_setback extends script.base_script
{
    // Only the six SWG-1044 markers have a slot. Ordinary city troops share the same creature names.
    static final String SLOT = "theedSetbackSlot";
    private static final String REPLAY = "endgame.theedSetback.replay";
    private static final String TROOPS = "endgame.theedSetback.troops";
    private static final String LOSSES = "endgame.theedSetback.losses";
    private static final String RECEIVED = "endgame.theedSetback.received";
    private static final int SIZE = 6;
    private static final int DEPLOY = 1, WITHDRAW = 2, KILLED = 3;

    public static void deploy(obj_id marker, obj_id actor) throws InterruptedException
    {
        int slot = getIntObjVar(marker, SLOT);
        String replay = theed_battle.currentReplay();
        if (slot < 1 || slot > SIZE || replay == null || !setObjVar(actor, SLOT, slot) ||
            !setObjVar(actor, REPLAY, replay) || attachScript(actor, "event.endgame.theed_setback") != SCRIPT_CONTINUE)
        {
            return;
        }
        utils.setScriptVar(marker, REPLAY, replay);
        report(actor, slot, replay, DEPLOY);
    }

    public static void withdraw(obj_id marker, obj_id actor) throws InterruptedException
    {
        String replay = utils.getStringScriptVar(marker, REPLAY);
        utils.removeScriptVar(marker, REPLAY);
        if (replay != null && replay.equals(theed_battle.currentReplay()))
        {
            report(actor, getIntObjVar(marker, SLOT), replay, WITHDRAW);
        }
    }

    public int OnDeath(obj_id self, obj_id killer, obj_id corpseId) throws InterruptedException
    {
        String replay = theed_battle.currentReplay();
        if (replay != null && replay.equals(getStringObjVar(self, REPLAY)) && !isIdNull(killer) && !self.equals(killer))
        {
            report(self, getIntObjVar(self, SLOT), replay, KILLED);
        }
        return SCRIPT_CONTINUE;
    }

    private static void report(obj_id actor, int slot, String replay, int event)
    {
        dictionary update = new dictionary();
        update.put("actor", actor);
        update.put("slot", slot);
        update.put("replay", replay);
        update.put("event", event);
        messageTo(getPlanetByName("naboo"), "theedSetbackUpdate", update, 0, false);
    }

    // Serialize both tiles on Naboo. The roster retains killed IDs through cleanup and authority changes.
    public static void update(obj_id planet, dictionary params) throws InterruptedException
    {
        String replay = theed_battle.currentReplay();
        if (replay == null || params == null || !replay.equals(params.getString("replay")) ||
            !planet.equals(getPlanetByName("naboo")))
        {
            return;
        }
        int event = params.getInt("event");
        int index = params.getInt("slot") - 1;
        obj_id actor = params.getObjId("actor");
        if (index < 0 || index >= SIZE || isIdNull(actor))
        {
            return;
        }
        if (!replay.equals(getStringObjVar(planet, REPLAY)))
        {
            if (event != DEPLOY || !setObjVar(planet, TROOPS, new obj_id[SIZE]) ||
                !setObjVar(planet, LOSSES, 0) || !setObjVar(planet, REPLAY, replay))
            {
                return;
            }
        }
        int losses = getIntObjVar(planet, LOSSES);
        obj_id[] troops = getObjIdArrayObjVar(planet, TROOPS);
        if (troops == null || troops.length != SIZE || (losses & (1 << index)) != 0)
        {
            return;
        }
        if (event == DEPLOY)
        {
            for (obj_id troop : troops)
            {
                if (actor.equals(troop))
                {
                    return;
                }
            }
            troops[index] = actor;
            setObjVar(planet, TROOPS, troops);
            return;
        }
        if (!actor.equals(troops[index]))
        {
            return;
        }
        if (event == WITHDRAW)
        {
            troops[index] = null;
            setObjVar(planet, TROOPS, troops);
            return;
        }
        if (event != KILLED)
        {
            return;
        }
        losses |= 1 << index;
        if (!setObjVar(planet, LOSSES, losses) || Integer.bitCount(losses) != SIZE / 2)
        {
            return;
        }
        // Only the third actual death can issue the warning. Never catch up on a later spawn.
        for (obj_id troop : troops)
        {
            if (isIdNull(troop))
            {
                return;
            }
        }
        dictionary notice = new dictionary();
        notice.put("replay", replay);
        messageToPlayersOnPlanet("theedSetbackComm", notice, 0, null, -1, false);
    }

    public static void deliver(obj_id player, dictionary params) throws InterruptedException
    {
        String replay = theed_battle.currentReplay();
        if (replay != null && params != null && replay.equals(params.getString("replay")) &&
            theed_battle.isRecipient(player) && !replay.equals(getStringObjVar(player, RECEIVED)) &&
            setObjVar(player, RECEIVED, replay))
        {
            // A dismissible comm supplies its own localized chat entry.
            commPlayers(player, "object/mobile/rebel_eow_male_01.iff", "", -1.0f, player,
                    prose.getPackage(new string_id("eow", "rebelloosing")));
        }
    }
}

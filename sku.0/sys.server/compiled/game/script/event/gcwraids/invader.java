package script.event.gcwraids;

import script.dictionary;
import script.library.ai_lib;
import script.library.utils;
import script.library.xp;
import script.location;
import script.obj_id;

public class invader extends script.base_script
{
    public invader()
    {
    }
    public static final String DATATABLE = "datatables/event/invasion/ewok_bonus_loot.iff";
    public int OnAttach(obj_id self) throws InterruptedException
    {
        messageTo(self, "startAttack", null, 1, false);
        messageTo(self, "goDie", null, 3600, false);
        return SCRIPT_CONTINUE;
    }
    public int startAttack(obj_id self, dictionary params) throws InterruptedException
    {
        float destinationOffset = getFloatObjVar(self, "auto_invasion.dest_offset");
        location adjustedLoc = utils.getRandomLocationInRing(getLocationObjVar(self, "auto_invasion.target"), 0, destinationOffset);
        ai_lib.aiPathTo(self, adjustedLoc);
        setMovementRun(self);
        return SCRIPT_CONTINUE;
    }
    public int goDie(obj_id self, dictionary params) throws InterruptedException
    {
        if (!ai_lib.isAiDead(self))
        {
            destroyObject(self);
        }
        return SCRIPT_CONTINUE;
    }
    private static final String RAID_CREDIT = "cityRaid.killCredit";

    public int OnDeath(obj_id self, obj_id killer, obj_id corpseId) throws InterruptedException
    {
        // Keep the encounter's actual actors (including pet owners and credited
        // healers) before corpse preparation clears creditForKills. An empty
        // list is a real death without player credit, distinct from a despawn.
        obj_id[] players = utils.getObjIdBatchScriptVar(self, xp.VAR_RARE_LOOT_PLAYERS);
        utils.setScriptVar(self, RAID_CREDIT, players == null ? new obj_id[0] : players);
        return SCRIPT_CONTINUE;
    }

    // A kill can leave a lootable corpse. Release the controller slot only when it is gone.
    public int OnDestroy(obj_id self) throws InterruptedException
    {
        obj_id mom = getObjIdObjVar(self, "auto_invasion.mom");
        if (isIdValid(mom))
        {
            dictionary params = new dictionary();
            params.put("myNumber", getIntObjVar(self, "auto_invasion.my_number"));
            params.put("deadGuy", self.getValue());
            obj_id[] players = utils.getObjIdArrayScriptVar(self, RAID_CREDIT);
            if (players != null)
            {
                params.put("defeated", true);
                if (players.length > 0)
                {
                    params.put("contributors", players);
                }
            }
            messageTo(mom, "invaderDied", params, 1, false);
        }
        return SCRIPT_CONTINUE;
    }
}

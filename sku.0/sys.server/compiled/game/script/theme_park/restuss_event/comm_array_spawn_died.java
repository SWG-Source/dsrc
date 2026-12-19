package script.theme_park.restuss_event;

import script.dictionary;
import script.obj_id;

public class comm_array_spawn_died extends script.base_script
{
    public comm_array_spawn_died()
    {
    }
    public int OnIncapacitated(obj_id self, obj_id killer) throws InterruptedException
    {
        if (hasObjVar(self, "respawn_called"))
        {
            return SCRIPT_CONTINUE;
        }
        else 
        {
            setObjVar(self, "respawn_called", 1);
        }
        obj_id mom = getObjIdObjVar(self, "mom");
        if (!isIdValid(mom))
        {
            return SCRIPT_CONTINUE;
        }
        int spawnNum = getIntObjVar(self, "spawn_number");
        if (getObjIdObjVar(mom, "spawned" + spawnNum) != self)
            return SCRIPT_CONTINUE;
        boolean rebel = "Rebel".equals(getStringObjVar(mom, "faction"));
        String datatable = getStringObjVar(mom, rebel ? "spawn_table_rebel" : "spawn_table_imperial");
        int respawnTime = dataTableGetInt(datatable, spawnNum, "respawn_time");
        dictionary info = new dictionary();
        info.put("spawnNumber", spawnNum);
        info.put("spawnMob", self);
        messageTo(mom, "tellingMomIDied", info, respawnTime > 0 ? respawnTime : 30, false);
        return SCRIPT_CONTINUE;
    }
}

package script.event.endgame;

import script.dictionary;
import script.library.advanced_turret;
import script.library.gcw;
import script.library.holiday;
import script.library.utils;
import script.location;
import script.obj_id;
import script.systems.gcw.gcw_city_kit_turret;

public class restart_turret extends script.base_script
{
    private static final String TURRET = "endgame.restartTurret";
    private static final String ARRIVAL = "endgame.theedArrival.replay";

    // Like restart_actor, the marker loads at freeze and owns one deployment during the battle.
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if (!hasMessageTo(self, "updateTurret"))
        {
            messageTo(self, "updateTurret", null, 1, false);
        }
        return SCRIPT_CONTINUE;
    }

    public int updateTurret(obj_id self, dictionary params) throws InterruptedException
    {
        if (!holiday.isEndgameActive())
        {
            return removeTurret(self);
        }
        if (!holiday.isEndgameRestartStage())
        {
            removeTurret(self);
        }
        else if (!utils.hasScriptVar(self, TURRET))
        {
            // Keep the ID after a combat loss. No replacement wave is scheduled.
            String faction = getStringObjVar(self, "turretFaction");
            if (!"Imperial".equals(faction) && !"Rebel".equals(faction))
            {
                return SCRIPT_CONTINUE;
            }
            location here = getLocation(self);
            here.y = getHeightAtLocation(here.x, here.z);
            // Fully built city kit ground weapon. Both finale defenses use the large block.
            int hp = gcw.GCW_CONSTRUCTION_MAXIMUM * gcw_city_kit_turret.CONSTRUCTION_HP_TURRET;
            obj_id turret = advanced_turret.createTurret(here, getYaw(self), advanced_turret.TYPE_BLOCK,
                    advanced_turret.SIZE_LARGE, advanced_turret.DAMAGE_ELEMENTAL_HEAT, 6000, 12000,
                    hp, 65.0f, 4.0f, faction);
            if (isIdValid(turret))
            {
                utils.setScriptVar(self, TURRET, turret);
                setName(turret, faction + " Turret");
                if ("Imperial".equals(faction) && theed_battle.inTheed(here))
                {
                    String replay = theed_battle.currentReplay();
                    if (replay != null)
                    {
                        utils.setScriptVar(self, ARRIVAL, replay);
                    }
                }
            }
        }
        if (utils.hasScriptVar(self, ARRIVAL))
        {
            theed_arrival.watch(self, utils.getStringScriptVar(self, ARRIVAL));
        }
        messageTo(self, "updateTurret", null, 5, false);
        return SCRIPT_CONTINUE;
    }

    public int theedArrivalScan(obj_id self, dictionary params) throws InterruptedException
    {
        theed_arrival.scan(self, utils.getStringScriptVar(self, ARRIVAL), params);
        return SCRIPT_CONTINUE;
    }

    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException
    {
        return removeTurret(self);
    }

    public int OnDestroy(obj_id self) throws InterruptedException
    {
        return removeTurret(self);
    }

    private int removeTurret(obj_id self) throws InterruptedException
    {
        obj_id turret = utils.getObjIdScriptVar(self, TURRET);
        if (isIdValid(turret) && exists(turret))
        {
            destroyObject(turret);
        }
        utils.removeScriptVar(self, TURRET);
        utils.removeScriptVar(self, ARRIVAL);
        return SCRIPT_CONTINUE;
    }
}

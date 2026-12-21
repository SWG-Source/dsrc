package script.event.endgame;

import script.dictionary;
import script.library.ai_lib;
import script.library.create;
import script.library.holiday;
import script.library.utils;
import script.location;
import script.obj_id;
import script.string_id;

public class giant_spawner extends script.base_script
{
    private static final String ENCOUNTER = "endgame.encounter";
    private static final int BOSS_HEALTH = 7400000;

    // One event marker per site. Only a nearby operator can request a fight.
    public int OnHearSpeech(obj_id self, obj_id speaker, String text) throws InterruptedException
    {
        if (!text.equals(getStringObjVar(self, "giantStart")) || !isGod(speaker) || !holiday.isEndgameRestartStage())
        {
            return SCRIPT_CONTINUE;
        }

        // A new start after defeat may overlap a lootable corpse. Keep it until normal decay or event stop.
        dictionary spawned = utils.getDictionaryScriptVar(self, ENCOUNTER);
        if (spawned == null)
        {
            spawned = new dictionary();
            utils.setScriptVar(self, ENCOUNTER, spawned);
        }
        for (Object key : spawned.keySet().toArray())
        {
            obj_id previous = (obj_id)key;
            if (!exists(previous))
            {
                spawned.remove(previous);
            }
            else if (!isDead(previous))
            {
                return SCRIPT_OVERRIDE;
            }
        }

        location here = getLocation(self);
        here.y = getHeightAtLocation(here.x, here.z);
        String profile = getStringObjVar(self, "giantProfile");
        obj_id giant = create.object(profile, here);
        if (!isIdValid(giant))
        {
            return SCRIPT_OVERRIDE;
        }
        spawned.put(giant, 1);
        setMaxAttrib(giant, HEALTH, BOSS_HEALTH);
        setAttrib(giant, HEALTH, BOSS_HEALTH);
        attachScript(giant, "event.endgame.giant_combat");
        setYaw(giant, getYaw(self));
        if ("eow_heroic_echo_wampa_hostile".equals(profile))
        {
            patrolDoaba(giant, here);
        }
        else
        {
            // Hold the plaza while idle. Normal pursuit and combat still apply.
            ai_lib.setDefaultCalmBehavior(giant, ai_lib.BEHAVIOR_SENTINEL);
        }
        if ("megawok".equals(profile))
        {
            setRangedIntCustomVarValue(giant, "/private/index_texture_1", 0);
            setRangedIntCustomVarValue(giant, "/private/index_color_1", 128);
            setRangedIntCustomVarValue(giant, "/private/index_color_2", 15);
        }
        if (hasObjVar(self, "giantWarning"))
        {
            sendSystemMessageGalaxy(new string_id("eow", getStringObjVar(self, "giantWarning")));
        }
        return SCRIPT_OVERRIDE;
    }

    private void patrolDoaba(obj_id guardian, location here) throws InterruptedException
    {
        // Open diagonal between the bank and hospital.
        location[] road = new location[4];
        for (int i = 0; i < road.length; ++i)
        {
            float x = 3226 + 9 * i;
            float z = 5422 - 9 * i;
            road[i] = new location(x, getHeightAtLocation(x, z), z, here.area);
        }
        ai_lib.setPatrolRandomPath(guardian, road);
    }

    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException
    {
        return removeEncounter(self);
    }

    public int OnDestroy(obj_id self) throws InterruptedException
    {
        return removeEncounter(self);
    }

    private int removeEncounter(obj_id self) throws InterruptedException
    {
        dictionary spawned = utils.getDictionaryScriptVar(self, ENCOUNTER);
        if (spawned != null)
        {
            utils.removeScriptVar(self, ENCOUNTER);
            for (Object key : spawned.keySet())
            {
                obj_id giant = (obj_id)key;
                if (exists(giant))
                {
                    destroyObject(giant);
                }
            }
        }
        return SCRIPT_CONTINUE;
    }
}

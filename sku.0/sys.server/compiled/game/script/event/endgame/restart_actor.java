package script.event.endgame;

import script.dictionary;
import script.library.ai_lib;
import script.library.create;
import script.library.holiday;
import script.library.utils;
import script.location;
import script.obj_id;

public class restart_actor extends script.base_script
{
    private static final String ACTOR = "endgame.restartActor";

    // One buildout marker per event actor. Its objvars are actor (creatures.tab name), actorLevel (optional) and
    // patrolX / patrolZ (optional, metres from the marker to the far end of a back-and-forth walk).
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if (!hasMessageTo(self, "updateActor"))
        {
            messageTo(self, "updateActor", null, 1, false);
        }
        return SCRIPT_CONTINUE;
    }

    // The holiday loads this marker at score freeze. The actor waits for the restart stage.
    public int updateActor(obj_id self, dictionary params) throws InterruptedException
    {
        if (!holiday.isEndgameActive())
        {
            return removeActor(self);
        }
        if (!holiday.isEndgameRestartStage())
        {
            removeActor(self);
        }
        else if (!utils.hasScriptVar(self, ACTOR))
        {
            // A defeated actor keeps its entry, so it is not replaced during the same battle.
            createActor(self);
        }
        messageTo(self, "updateActor", null, 5, false);
        return SCRIPT_CONTINUE;
    }

    private void createActor(obj_id self) throws InterruptedException
    {
        location here = getLocation(self);
        here.y = getHeightAtLocation(here.x, here.z);
        int level = hasObjVar(self, "actorLevel") ? getIntObjVar(self, "actorLevel") : -1;
        obj_id actor = create.object(getStringObjVar(self, "actor"), here, level);
        if (!isIdValid(actor))
        {
            return;
        }
        utils.setScriptVar(self, ACTOR, actor);
        if (hasObjVar(self, theed_setback.SLOT))
        {
            theed_setback.deploy(self, actor);
        }
        setYaw(actor, getYaw(self));
        if (hasObjVar(self, "patrolX") || hasObjVar(self, "patrolZ"))
        {
            float x = here.x + getFloatObjVar(self, "patrolX");
            float z = here.z + getFloatObjVar(self, "patrolZ");
            location[] route = { new location(x, getHeightAtLocation(x, z), z, here.area), here };
            ai_lib.setPatrolPath(actor, route);
        }
        else
        {
            ai_lib.setDefaultCalmBehavior(actor, ai_lib.BEHAVIOR_SENTINEL);
        }
    }

    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException
    {
        return removeActor(self);
    }

    public int OnDestroy(obj_id self) throws InterruptedException
    {
        return removeActor(self);
    }

    private int removeActor(obj_id self) throws InterruptedException
    {
        obj_id actor = utils.getObjIdScriptVar(self, ACTOR);
        // exists only checks this server. destroyObject also reaches an actor that moved to another server.
        if (isIdValid(actor))
        {
            if (hasObjVar(self, theed_setback.SLOT))
            {
                theed_setback.withdraw(self, actor);
            }
            destroyObject(actor);
        }
        utils.removeScriptVar(self, ACTOR);
        return SCRIPT_CONTINUE;
    }
}

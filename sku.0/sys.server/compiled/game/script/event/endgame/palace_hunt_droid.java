package script.event.endgame;

import script.library.ai_lib;
import script.library.create;
import script.library.holiday;
import script.library.utils;
import script.location;
import script.obj_id;

public class palace_hunt_droid extends script.base_script
{
    private static final String DROID = "endgame.palaceHuntDroid";

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if (!holiday.isEndgameActive())
        {
            return SCRIPT_CONTINUE;
        }
        obj_id previous = utils.getObjIdScriptVar(self, DROID);
        if (isIdValid(previous) && exists(previous))
        {
            return SCRIPT_CONTINUE;
        }
        location here = getLocation(self);
        here.y = getHeightAtLocation(here.x, here.z);
        obj_id droid = create.object("ra7_bug_droid", here);
        if (isIdValid(droid))
        {
            utils.setScriptVar(self, DROID, droid);
            setYaw(droid, getYaw(self));
            setInvulnerable(droid, true);
            ai_lib.setDefaultCalmBehavior(droid, ai_lib.BEHAVIOR_SENTINEL);
            attachScript(droid, "conversation.scavenger_collection_droid");
        }
        return SCRIPT_CONTINUE;
    }

    // Removing the event buildout unloads its marker without necessarily destroying it.
    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException
    {
        return removeDroid(self);
    }

    public int OnDestroy(obj_id self) throws InterruptedException
    {
        return removeDroid(self);
    }

    private int removeDroid(obj_id self) throws InterruptedException
    {
        obj_id droid = utils.getObjIdScriptVar(self, DROID);
        if (isIdValid(droid) && exists(droid))
        {
            destroyObject(droid);
        }
        utils.removeScriptVar(self, DROID);
        return SCRIPT_CONTINUE;
    }
}

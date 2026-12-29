package script.event.endgame;

import script.dictionary;
import script.library.ai_lib;
import script.library.create;
import script.library.holiday;
import script.library.utils;
import script.location;
import script.obj_id;

public class rebel_specialist extends script.base_script
{
    // The marker reconstructs the Moenia starport approach from its closing portal and floor.
    private static final String OFFICER = "endgame.rebelSpecialist";

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if (!hasMessageTo(self, "updateSpecialist"))
        {
            messageTo(self, "updateSpecialist", null, 1, false);
        }
        return SCRIPT_CONTINUE;
    }

    public int updateSpecialist(obj_id self, dictionary params) throws InterruptedException
    {
        if (!holiday.isEndgameActive())
        {
            return removeSpecialist(self);
        }
        // The marker can load before the score freeze is recorded. Keep one officer across the restart.
        int stage = holiday.getEndgameStage();
        if (stage != holiday.ENDGAME_STAGE_SCORE_FREEZE && stage != holiday.ENDGAME_STAGE_RESTART)
        {
            removeSpecialist(self);
        }
        else if (!utils.hasScriptVar(self, OFFICER))
        {
            location here = getLocation(self);
            here.y = getHeightAtLocation(here.x, here.z);
            obj_id officer = create.object("eow_rebel_reward_vendor", here);
            if (isIdValid(officer))
            {
                utils.setScriptVar(self, OFFICER, officer);
                setYaw(officer, getYaw(self));
                ai_lib.setDefaultCalmBehavior(officer, ai_lib.BEHAVIOR_SENTINEL);
            }
        }
        messageTo(self, "updateSpecialist", null, 5, false);
        return SCRIPT_CONTINUE;
    }

    public int OnUnloadedFromMemory(obj_id self) throws InterruptedException
    {
        return removeSpecialist(self);
    }

    public int OnDestroy(obj_id self) throws InterruptedException
    {
        return removeSpecialist(self);
    }

    private int removeSpecialist(obj_id self) throws InterruptedException
    {
        obj_id officer = utils.getObjIdScriptVar(self, OFFICER);
        if (isIdValid(officer))
        {
            destroyObject(officer);
        }
        utils.removeScriptVar(self, OFFICER);
        return SCRIPT_CONTINUE;
    }
}

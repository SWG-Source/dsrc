package script.systems.gcw;

import script.dictionary;
import script.library.ai_lib;
import script.library.gcw;
import script.library.utils;
import script.location;
import script.obj_id;

public class gcw_strike_team_member extends script.base_script
{
    public gcw_strike_team_member()
    {
    }
    // OWNER DECISION: the notes give no pursuit range or pace. GU-21.1-003 only says the troops have looser orders and move around after landing.
    public static final float HUNT_PULSE = 10.0f;
    public static final float ENGAGE_RANGE = 64.0f;
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        destroyObject(self);
        return SCRIPT_CONTINUE;
    }
    public int OnAttach(obj_id self) throws InterruptedException
    {
        messageTo(self, "strikeTeamHunt", null, 1, false);
        messageTo(self, "strikeTeamDespawnCheck", null, gcw.STRIKE_TEAM_LIFETIME, false);
        return SCRIPT_CONTINUE;
    }
    public int strikeTeamDespawnCheck(obj_id self, dictionary params) throws InterruptedException
    {
        int delay = gcw.getStrikeTeamDespawnDelay(ai_lib.isAiDead(self), ai_lib.isInCombat(self));
        if (delay == gcw.STRIKE_TEAM_DESPAWN_NOW)
        {
            destroyObject(self);
        }
        else if (delay > 0)
        {
            messageTo(self, "strikeTeamDespawnCheck", null, delay, false);
        }
        return SCRIPT_CONTINUE;
    }
    // After landing the troops do not hold at the shuttle. They spread out and close on the target, and attack when it is in reach.
    public int strikeTeamHunt(obj_id self, dictionary params) throws InterruptedException
    {
        if (ai_lib.isAiDead(self))
        {
            return SCRIPT_CONTINUE;
        }
        if (!ai_lib.isInCombat(self))
        {
            obj_id target = getObjIdObjVar(self, gcw.STRIKE_TEAM_TARGET);
            if (isIdValid(target) && exists(target) && !isDead(target) && !isIncapacitated(target) && getLocation(target).area.equals(getLocation(self).area))
            {
                if (getDistance(self, target) <= ENGAGE_RANGE && pvpCanAttack(self, target))
                {
                    startCombat(self, target);
                }
                else
                {
                    ai_lib.aiPathTo(self, utils.getRandomLocationInRing(getLocation(target), 4.0f, 16.0f));
                    setMovementRun(self);
                }
            }
            else
            {
                location here = getLocation(self);
                loiterLocation(self, here, 4.0f, 16.0f, 4.0f, 10.0f);
            }
        }
        messageTo(self, "strikeTeamHunt", null, HUNT_PULSE, false);
        return SCRIPT_CONTINUE;
    }
}

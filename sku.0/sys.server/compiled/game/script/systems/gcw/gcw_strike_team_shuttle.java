package script.systems.gcw;

import script.dictionary;
import script.library.gcw;
import script.obj_id;

public class gcw_strike_team_shuttle extends script.base_script
{
    public gcw_strike_team_shuttle()
    {
    }
    // Landing times match the existing lambda (event.shuttle_control) and YT-2400 (volcano_event_manager) landings.
    public static final float LAMBDA_LANDING_TIME = 17.0f;
    public static final float YT2400_LANDING_TIME = 34.0f;
    // Same wait as the event perk shuttle before it may take off, and the same cleanup after take off as event.shuttle_control.
    public static final float GROUND_TIME = 40.0f;
    public static final float TAKE_OFF_TIME = 20.0f;
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        destroyObject(self);
        return SCRIPT_CONTINUE;
    }
    private boolean isLambda(obj_id self) throws InterruptedException
    {
        return "imperial".equals(getStringObjVar(self, gcw.STRIKE_TEAM_FACTION));
    }
    public int landStrikeTeamShuttle(obj_id self, dictionary params) throws InterruptedException
    {
        if (isLambda(self))
        {
            queueCommand(self, (-1114832209), self, "", COMMAND_PRIORITY_FRONT);
            setPosture(self, POSTURE_PRONE);
            messageTo(self, "deployStrikeTeam", null, LAMBDA_LANDING_TIME, false);
        }
        else
        {
            queueCommand(self, (-1465754503), self, "", COMMAND_PRIORITY_FRONT);
            setPosture(self, POSTURE_UPRIGHT);
            messageTo(self, "deployStrikeTeam", null, YT2400_LANDING_TIME, false);
        }
        return SCRIPT_CONTINUE;
    }
    public int deployStrikeTeam(obj_id self, dictionary params) throws InterruptedException
    {
        gcw.spawnStrikeTeam(self);
        messageTo(self, "strikeTeamShuttleTakeOff", null, GROUND_TIME, false);
        return SCRIPT_CONTINUE;
    }
    public int strikeTeamShuttleTakeOff(obj_id self, dictionary params) throws InterruptedException
    {
        if (isLambda(self))
        {
            queueCommand(self, (-1465754503), self, "", COMMAND_PRIORITY_FRONT);
            setPosture(self, POSTURE_UPRIGHT);
        }
        else
        {
            queueCommand(self, (-1114832209), self, "", COMMAND_PRIORITY_FRONT);
            setPosture(self, POSTURE_PRONE);
        }
        messageTo(self, "strikeTeamShuttleCleanUp", null, TAKE_OFF_TIME, false);
        return SCRIPT_CONTINUE;
    }
    public int strikeTeamShuttleCleanUp(obj_id self, dictionary params) throws InterruptedException
    {
        destroyObject(self);
        return SCRIPT_CONTINUE;
    }
}

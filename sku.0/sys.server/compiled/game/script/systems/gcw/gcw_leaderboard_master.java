package script.systems.gcw;

import script.dictionary;
import script.library.gcw_leaderboard;
import script.library.waypoint_travel;
import script.obj_id;

// Attached to the Tatooine planet object by planet.planet_base. Holds the galaxy's GCW leaderboards
// and ends each weekly period at Thursday 19:00:00 GMT.
public class gcw_leaderboard_master extends script.base_script
{
    public gcw_leaderboard_master()
    {
    }
    public int OnAttach(obj_id self) throws InterruptedException
    {
        messageTo(self, gcw_leaderboard.HANDLER_INIT, null, 1.0f, false);
        return SCRIPT_CONTINUE;
    }
    public int handleGcwLeaderboardInit(obj_id self, dictionary params) throws InterruptedException
    {
        // Arm before reading the current period. If startup crosses Thursday 19:00 GMT,
        // either this check or the pending alarm will still close the week.
        armPeriodEnd(self);
        closePeriods(self);
        return SCRIPT_CONTINUE;
    }
    public int handleGcwLeaderboardPeriodEnd(obj_id self, dictionary params) throws InterruptedException
    {
        closePeriods(self);
        armPeriodEnd(self);
        return SCRIPT_CONTINUE;
    }
    public int handleGcwLeaderboardScore(obj_id self, dictionary params) throws InterruptedException
    {
        closePeriods(self);
        gcw_leaderboard.recordScore(self, params);
        return SCRIPT_CONTINUE;
    }
    public int handleGcwLeaderboardRequest(obj_id self, dictionary params) throws InterruptedException
    {
        closePeriods(self);
        obj_id player = params.getObjId("player");
        if (!isIdValid(player))
        {
            return SCRIPT_CONTINUE;
        }
        dictionary d = gcw_leaderboard.buildDisplay(self, params.getInt("board"), params.getInt("slot"), params.getString("ownId"));
        d.put("title", params.getString("title"));
        messageTo(player, gcw_leaderboard.HANDLER_DISPLAY, d, 0, false);
        return SCRIPT_CONTINUE;
    }
    public int requestWaypointTravel(obj_id self, dictionary params) throws InterruptedException
    {
        closePeriods(self);
        waypoint_travel.collectGcw(self, params);
        return SCRIPT_CONTINUE;
    }
    public void armPeriodEnd(obj_id self) throws InterruptedException
    {
        if (!hasMessageTo(self, gcw_leaderboard.HANDLER_PERIOD_END))
        {
            createWeeklyAlarmClock(self, gcw_leaderboard.HANDLER_PERIOD_END, null, DAY_OF_WEEK_THU, 19, 0, 0);
        }
    }
    public void closePeriods(obj_id self) throws InterruptedException
    {
        dictionary ended = gcw_leaderboard.closeEndedPeriods(self);
        waypoint_travel.sampleControl(self);
        if (ended != null)
        {
            handlePeriodResults(self, ended);
        }
    }
    // The winners of the period that ended are the leading entries of each board in "ended".
    public void handlePeriodResults(obj_id self, dictionary ended) throws InterruptedException
    {
        gcw_leaderboard.sendPlayerWinners(ended);
        gcw_leaderboard.sendEntityWinners(ended);
    }
}

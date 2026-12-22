package script.systems.missions.dynamic;

import script.dictionary;
import script.library.locations;
import script.library.missions;
import script.library.utils;
import script.location;
import script.obj_id;
import script.string_id;

public class mission_bounty extends script.systems.missions.base.mission_dynamic_base
{
    public mission_bounty()
    {
    }
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if (hasObjVar(self, "objTarget"))
        {
            refreshAcceptedBounty(self);
        }
        if (!hasScript(self, "systems.missions.base.mission_cleanup_tracker"))
        {
            attachScript(self, "systems.missions.base.mission_cleanup_tracker");
        }
        if (hasObjVar(self, "movingTarget"))
        {
            if (hasObjVar(self, "intTargetSpawned"))
            {
                removeObjVar(self, "movingTarget");
            }
            else 
            {
                dictionary d = new dictionary();
                d.put("moveTargetSequence", utils.getIntScriptVar(self, "moveTargetSequence"));
                messageTo(self, "moveTarget", d, rand(30, 60), false);
            }
        }
        return SCRIPT_CONTINUE;
    }
    private void refreshAcceptedBounty(obj_id mission) throws InterruptedException
    {
        // Reconcile missed transfers on the existing bounty manager's update cadence.
        if (!utils.hasScriptVar(mission, "bountyTitleQueued"))
        {
            int seconds = utils.stringToInt(getConfigSetting("GameServer", "jediUpdateLocationTimeSeconds"));
            if (seconds <= 0)
            {
                seconds = 60 * 5; // ConfigServerGame default
            }
            if (messageTo(mission, "checkBountyTitle", null, seconds, false))
            {
                utils.setScriptVar(mission, "bountyTitleQueued", 1);
            }
        }
        dictionary mark = requestJedi(getObjIdObjVar(mission, "objTarget"));
        if (mark != null && mark.containsKey("bountyValue"))
        {
            refreshBountyTitle(mission, mark.getInt("bountyValue"), mark.getInt("spaceBounty"));
        }
    }
    public int checkBountyTitle(obj_id self, dictionary params) throws InterruptedException
    {
        utils.removeScriptVar(self, "bountyTitleQueued");
        if (hasObjVar(self, "objTarget") && isIdValid(getMissionHolder(self)))
        {
            refreshAcceptedBounty(self);
        }
        return SCRIPT_CONTINUE;
    }
    public int onArrivedAtLocation(obj_id self, dictionary params) throws InterruptedException
    {
        debugServerConsoleMsg(self, "Arrived at location message");
        obj_id objPlayer = getMissionHolder(self);
        dictionary dctParams = new dictionary();
        dctParams.put("objMission", self);
        messageTo(objPlayer, "bounty_Arrival", dctParams, 0, true);
        return SCRIPT_CONTINUE;
    }
    public int abortMission(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id target = getObjIdObjVar(self, "objTarget");
        obj_id owner = getMissionHolder(self);
        if (isIdValid(target) && isIdValid(owner))
        {
            removeJediBounty(target, owner);
        }
        if (isIdValid(owner))
        {
            setObjVar(owner, "intState", missions.STATE_MISSION_COMPLETE);
        }
        dictionary newParams = new dictionary();
        if (target == null)
        {
            target = obj_id.NULL_ID;
        }
        newParams.put("target", target);
        bountyIncomplete(self, newParams);
        return SCRIPT_CONTINUE;
    }
    public int timedOutMission(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id target = getObjIdObjVar(self, "objTarget");
        obj_id owner = getMissionHolder(self);
        if (isIdValid(target) && isIdValid(owner))
        {
            removeJediBounty(target, owner);
        }
        if (isIdValid(owner))
        {
            setObjVar(owner, "intState", missions.STATE_MISSION_COMPLETE);
        }
        dictionary newParams = new dictionary();
        if (target == null)
        {
            target = obj_id.NULL_ID;
        }
        newParams.put("target", target);
        bountyTimedOut(self, newParams);
        return SCRIPT_CONTINUE;
    }
    public int OnStartMission(obj_id self, dictionary params) throws InterruptedException
    {
        setupInvisibleWaypoint(self);
        if (!hasObjVar(self, "objTarget"))
        {
            setObjVar(self, "intMissionDynamic", 1);
            location locSpawnLocation = getLocationObjVar(self, "locSpawnLocation");
            setObjVar(self, "locSpawnLocation", locSpawnLocation);
            setupSpawn(self, locSpawnLocation);
        }
        else 
        {
            obj_id objTarget = getObjIdObjVar(self, "objTarget");
            dictionary dctParams = new dictionary();
            dctParams.put("objMission", self);
            dctParams.put("objKiller", getMissionHolder(self));
            refreshAcceptedBounty(self);
            messageTo(objTarget, "addJediListener", dctParams, 0, true);
            dictionary d = new dictionary();
            d.put("gametime", getGameTime());
            messageTo(objTarget, "handleUpdateBountyMissionTime", d, 0.0f, true);
        }
        setObjVar(self, "intState", STATE_BOUNTY_INFORMANT);
        obj_id objMissionData = getMissionData(self);
        obj_id objPlayer = getMissionHolder(self);
        int intMissionDifficulty = getIntObjVar(objMissionData, "intBountyDifficulty");
        String strEventName = "";
        if (intMissionDifficulty == 1)
        {
            strEventName = "EasyBountyMissionGranted";
        }
        else 
        {
            strEventName = "HardBountyMissionGranted";
        }
        dictionary dctParams = new dictionary();
        dctParams.put("eventName", strEventName);
        messageTo(objPlayer, "handleHolocronEvent", dctParams, 0, false);
        return SCRIPT_CONTINUE;
    }
    public int bountyIncomplete(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id objPlayer = getMissionHolder(self);
        String strTitleString = MISSION_INCOMPLETE_PERSISTENT_MESSAGE;
        obj_id objMissionData = getMissionData(self);
        int intStringId = getIntObjVar(objMissionData, "intStringId");
        String strMessageString = "m" + intStringId + "d";
        string_id strMessage = new string_id(GENERIC_MISSION_MESSAGE_STRING_FILE, "incomplete");
        sendSystemMessage(objPlayer, strMessage);
        sendMissionPersistentMessage(self, "incomplete");
        if (hasObjVar(objMissionData, "jediBonusReward"))
        {
            missions.increaseBountyJediKillTracking(objPlayer, missions.ABORTS);
        }
        endMission(self);
        return SCRIPT_CONTINUE;
    }
    public int bountyTimedOut(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id objPlayer = getMissionHolder(self);
        String strTitleString = MISSION_TIMED_OUT_PERSISTENT_MESSAGE;
        obj_id objMissionData = getMissionData(self);
        int intStringId = getIntObjVar(objMissionData, "intStringId");
        String strMessageString = "m" + intStringId + "d";
        string_id strMessage = new string_id(GENERIC_MISSION_MESSAGE_STRING_FILE, "timed_out");
        sendSystemMessage(objPlayer, strMessage);
        sendMissionPersistentMessage(self, "timed_out");
        if (hasObjVar(objMissionData, "jediBonusReward"))
        {
            missions.increaseBountyJediKillTracking(objPlayer, missions.TIMEOUTS);
        }
        endMission(self);
        return SCRIPT_CONTINUE;
    }
    public int bountyFailure(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id objPlayer = getMissionHolder(self);
        string_id strMessage = new string_id(GENERIC_MISSION_MESSAGE_STRING_FILE, "failed");
        sendSystemMessage(objPlayer, strMessage);
        String strTitleString = MISSION_FAILURE_PERSISTENT_MESSAGE;
        obj_id objMissionData = getMissionData(self);
        int intStringId = getIntObjVar(objMissionData, "intStringId");
        String strMessageString = "m" + intStringId + "d";
        sendMissionPersistentMessage(self, "fail");
        if (hasObjVar(objMissionData, "jediBonusReward"))
        {
            missions.increaseBountyJediKillTracking(objPlayer, missions.LOSSES);
        }
        endMission(self);
        return SCRIPT_CONTINUE;
    }
    public int bountySuccess(obj_id self, dictionary params) throws InterruptedException
    {
        if (!hasObjVar(self, "intCompleted"))
        {
            setObjVar(self, "intCompleted", 1);
            obj_id objPlayer = getMissionHolder(self);
            deliverReward(self);
            playMusic(objPlayer, "sound/music_mission_complete.snd");
            endMission(self);
        }
        return SCRIPT_CONTINUE;
    }
    public int OnEndMission(obj_id self, dictionary params) throws InterruptedException
    {
        cleanupObjects(self);
        debugServerConsoleMsg(self, "Ending mission");
        cleanupLocationTargets(self);
        debugServerConsoleMsg(self, "cleaned up locationt argets, getting objwaypoint objvars");
        obj_id objTargetWaypoint = getObjIdObjVar(self, "objTargetWaypoint");
        debugServerConsoleMsg(self, "got waypoint objvar");
        if (objTargetWaypoint == null)
        {
            debugServerConsoleMsg(self, "objTargetWaypoint ObjVar is null!");
            return SCRIPT_CONTINUE;
        }
        debugServerConsoleMsg(self, "ObjTargetWaypoint is " + objTargetWaypoint);
        setWaypointActive(objTargetWaypoint, false);
        setWaypointVisible(objTargetWaypoint, false);
        destroyObject(objTargetWaypoint);
        return SCRIPT_CONTINUE;
    }
    public int targetInWater(obj_id self, dictionary params) throws InterruptedException
    {
        dictionary dctParams = new dictionary();
        obj_id objPlayer = getMissionHolder(self);
        obj_id objDroid = getObjIdObjVar(self, "objDroid");
        int intDroidType = getIntObjVar(self, "intDroidType");
        int intTrackType = getIntObjVar(self, "intTrackType");
        dctParams.put("intDroidType", intDroidType);
        dctParams.put("objDroid", objDroid);
        dctParams.put("intTrackType", intTrackType);
        dctParams.put("objPlayer", objPlayer);
        messageTo(self, "findTarget", dctParams, 10, true);
        return SCRIPT_CONTINUE;
    }
    public int findTarget(obj_id self, dictionary params) throws InterruptedException
    {
        debugServerConsoleMsg(self, "Tracking target");
        dictionary dctParams = new dictionary();
        obj_id objPlayer = getMissionHolder(self);
        utils.setScriptVar(self, "intTracking", 1);
        obj_id objDroid = params.getObjId("objDroid");
        int intDroidType = params.getInt("intDroidType");
        int intTrackType = params.getInt("intTrackType");
        location locCurrentLocation = getLocation(objPlayer);
        String strHomePlanet = locCurrentLocation.area;
        debugServerConsoleMsg(self, "strHomePlanet is " + strHomePlanet);
        obj_id objMissionData = getMissionData(self);
        int intTrackChance = getSkillStatMod(objPlayer, "droid_track_chance");
        int intFindChance = getSkillStatMod(objPlayer, "droid_find_chance");
        int intTracksLeft = getSkillStatMod(objPlayer, "droid_tracks");
        int intTrackSpeed = getSkillStatMod(objPlayer, "droid_track_speed");
        int intFindSpeed = getSkillStatMod(objPlayer, "droid_find_speed");
        LOG("missions", "intTrackSpeed = " + intTrackSpeed);
        LOG("missions", "intFindSpeed = " + intFindSpeed);
        location locPlayerLocation = getLocation(objPlayer);
        float fltDistance = 0;
        if (!hasObjVar(self, "objTarget"))
        {
            location locSpawnLocation = getLocationObjVar(self, "locSpawnLocation");
            fltDistance = getDistance(locPlayerLocation, locSpawnLocation);
            if (!locPlayerLocation.area.equals(locSpawnLocation.area))
            {
                fltDistance = fltDistance + 8000;
            }
        }
        else 
        {
            fltDistance = rand(5000, 15000);
        }
        LOG("missions", "fltDistance is " + fltDistance);
        float fltBaseFindSpeed = fltDistance / 150;
        float fltBaseTrackSpeed = fltDistance / 75;
        LOG("missions", "base find speed is " + fltBaseFindSpeed);
        LOG("missions", "base track speed is " + fltBaseTrackSpeed);
        fltBaseFindSpeed = fltBaseFindSpeed + BOUNTY_FIND_SPEED;
        fltBaseTrackSpeed = fltBaseTrackSpeed + BOUNTY_TRACK_SPEED;
        LOG("missions", "base1 find speed is " + fltBaseFindSpeed);
        LOG("missions", "base1 track speed is " + fltBaseTrackSpeed);
        fltBaseFindSpeed = fltBaseFindSpeed + rand(60, 120);
        fltBaseTrackSpeed = fltBaseTrackSpeed + rand(60, 180);
        LOG("missions", "base2 find speed is " + fltBaseFindSpeed);
        LOG("missions", "base2 track speed is " + fltBaseTrackSpeed);
        float fltTrackSpeed = (intTrackSpeed);
        float fltFindSpeed = (intFindSpeed);
        fltTrackSpeed = 1.0f - (fltTrackSpeed / 100);
        fltFindSpeed = 1.0f - (fltFindSpeed / 100);
        if (fltTrackSpeed <= 0)
        {
            fltTrackSpeed = 0.01f;
        }
        if (fltFindSpeed <= 0)
        {
            fltFindSpeed = 0.01f;
        }
        fltTrackSpeed = fltBaseTrackSpeed * fltTrackSpeed;
        fltFindSpeed = fltBaseFindSpeed * fltFindSpeed;
        if (fltTrackSpeed < 30)
        {
            fltTrackSpeed = 30.0f;
        }
        if (fltFindSpeed < 60)
        {
            fltFindSpeed = 60.0f;
        }
        int intRoll = rand(1, 100);
        if (intTrackType == DROID_TRACK_TARGET)
        {
            debugServerConsoleMsg(self, "track type is DROID_TRACK_TARGER");
            if (intRoll <= intFindChance)
            {
                if (intRoll <= intTrackChance)
                {
                    utils.setScriptVar(self, "intTracking", 1);
                    dctParams.put("intDroidType", intDroidType);
                    dctParams.put("strHomePlanet", locCurrentLocation.area);
                    dctParams.put("intTracksLeft", intTracksLeft);
                    dctParams.put("fltTrackSpeed", fltTrackSpeed);
                    dctParams.put("intTrackType", intTrackType);
                    messageTo(self, "probe_Droid_Response", dctParams, fltTrackSpeed, true);
                }
                else 
                {
                    utils.setScriptVar(self, "intTracking", 1);
                    dctParams.put("intDroidType", intDroidType);
                    dctParams.put("strHomePlanet", locCurrentLocation.area);
                    dctParams.put("intTracksLeft", 1);
                    dctParams.put("intTrackType", intTrackType);
                    messageTo(self, "probe_Droid_Response", dctParams, fltFindSpeed, true);
                }
            }
            else 
            {
                messageTo(self, "probe_Droid_Find_Fail", null, rand(0, 5), true);
                return SCRIPT_CONTINUE;
            }
        }
        else if (intTrackType == DROID_FIND_TARGET)
        {
            if (intRoll <= intFindChance)
            {
                debugServerConsoleMsg(self, "finding target at speed " + fltFindSpeed);
                utils.setScriptVar(self, "intTracking", 1);
                dctParams.put("intDroidType", intDroidType);
                dctParams.put("strHomePlanet", locCurrentLocation.area);
                dctParams.put("intTracksLeft", 1);
                dctParams.put("intTrackType", intTrackType);
                messageTo(self, "probe_Droid_Response", dctParams, fltFindSpeed, true);
            }
            else 
            {
                messageTo(self, "probe_Droid_Find_Fail", null, rand(0, 5), true);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int probe_Droid_Find_Fail(obj_id self, dictionary params) throws InterruptedException
    {
        string_id strSpam = new string_id("mission/mission_generic", "target_not_found_" + rand(1, 6));
        sendSystemMessage(getMissionHolder(self), strSpam);
        finishTracking(self);
        return SCRIPT_CONTINUE;
    }
    public int probe_Droid_Track_Lost(obj_id self, dictionary params) throws InterruptedException
    {
        string_id strSpam = new string_id("mission/mission_generic", "target_track_lost");
        sendSystemMessage(getMissionHolder(self), strSpam);
        return SCRIPT_CONTINUE;
    }
    private static boolean spaceReport(location loc)
    {
        return loc.area.startsWith("space_");
    }
    private void reportWaypoint(obj_id mission, obj_id hunter, location loc) throws InterruptedException
    {
        boolean inSpace = spaceReport(loc);
        updateMissionWaypoint(mission, inSpace ? new location(0, 0, 0, loc.area) : loc);
        sendSystemMessage(hunter, new string_id("mission/mission_generic",
                inSpace ? "target_location_updated_space" : "target_location_updated_ground"));
    }
    private void spaceTrackingNotice(obj_id hunter) throws InterruptedException
    {
        sendSystemMessage(hunter, new string_id("mission/mission_generic", "target_location_updated_space"));
        sendSystemMessage(hunter, new string_id("mission/mission_generic", "target_continue_tracking"));
    }
    private void finishTracking(obj_id mission) throws InterruptedException
    {
        if (utils.hasScriptVar(mission, "spaceSeekerTracking"))
        {
            utils.removeScriptVar(mission, "spaceSeekerTracking");
            spaceTrackingNotice(getMissionHolder(mission));
        }
        utils.removeScriptVar(mission, "intTracking");
    }
    public int probe_Droid_Response(obj_id self, dictionary params) throws InterruptedException
    {
        dictionary dctParams = new dictionary();
        obj_id objMissionData = getMissionData(self);
        obj_id objPlayer = getMissionHolder(self);
        String strHomePlanet = params.getString("strHomePlanet");
        int intTracksLeft = params.getInt("intTracksLeft");
        intTracksLeft = intTracksLeft - 1;
        if (intTracksLeft < 0)
        {
            debugServerConsoleMsg(self, "intTracksLeft is " + intTracksLeft);
            finishTracking(self);
            messageTo(self, "probe_Droid_Track_Lost", dctParams, rand(5, 10), false);
            return SCRIPT_CONTINUE;
        }
        if (strHomePlanet != null && strHomePlanet.equals("dungeon1"))
        {
            string_id strSpam = new string_id("mission/mission_generic", "out_in_space");
            sendSystemMessage(objPlayer, strSpam);
            finishTracking(self);
            messageTo(self, "probe_Droid_Track_Lost", dctParams, rand(5, 10), false);
            return SCRIPT_CONTINUE;
        }
        params.put("intTracksLeft", intTracksLeft);
        if (hasObjVar(objMissionData, "objTarget"))
        {
            // Always sample the mark on its authoritative process, even if a
            // local proxy has a location. Never persist a structure's lists.
            obj_id target = getObjIdObjVar(objMissionData, "objTarget");
            dictionary request = new dictionary();
            request.put("mission", self);
            request.put("params", params);
            if (!isIdValid(target) || !messageTo(target, "requestBountyDroidReport", request, 0, false, self, "bountyDroidUnavailable"))
            {
                return bountyDroidUnavailable(self, request);
            }
            return SCRIPT_CONTINUE;
        }
        location loc = hasObjVar(objMissionData, "intTargetCreated") ?
                getMissionStartLocation(objMissionData) : getLocationObjVar(self, "locSpawnLocation");
        return deliverDroidReport(self, params, loc, null);
    }
    public int bountyDroidUnavailable(obj_id self, dictionary request) throws InterruptedException
    {
        if (utils.hasScriptVar(self, "intTracking"))
        {
            sendSystemMessage(getMissionHolder(self), new string_id("mission/mission_generic", "jedi_not_online"));
            finishTracking(self);
            messageTo(self, "probe_Droid_Track_Lost", null, rand(5, 10), false);
        }
        return SCRIPT_CONTINUE;
    }
    public int receiveBountyDroidReport(obj_id self, dictionary report) throws InterruptedException
    {
        if (!utils.hasScriptVar(self, "intTracking"))
        {
            return SCRIPT_CONTINUE;
        }
        return deliverDroidReport(self, report.getDictionary("params"), report.getLocation("location"), report);
    }
    private int deliverDroidReport(obj_id self, dictionary params, location locSpawnLocation, dictionary report) throws InterruptedException
    {
        obj_id objMissionData = getMissionData(self);
        obj_id objPlayer = getMissionHolder(self);
        String strHomePlanet = params.getString("strHomePlanet");
        int intTracksLeft = params.getInt("intTracksLeft");
        float fltTrackSpeed = params.getFloat("fltTrackSpeed");
        fltTrackSpeed = fltTrackSpeed / 4;
        int intDroidType = params.getInt("intDroidType");
        if ((toLower(locSpawnLocation.area)).startsWith("kashyyyk") && intDroidType == DROID_PROBOT)
        {
            sendSystemMessage(objPlayer, new string_id("mission/mission_generic", "no_seek_kashyyyk"));
            finishTracking(self);
            return SCRIPT_CONTINUE;
        }
        if (report != null && "dungeon1".equals(locSpawnLocation.area) && intDroidType == DROID_PROBOT &&
                "nova_orion_station".equals(getBuildoutAreaName(locSpawnLocation.x, locSpawnLocation.z, "dungeon1")))
        {
            sendSystemMessage(objPlayer, new string_id("mission/mission_generic", "bounty_on_nova_orion"));
            finishTracking(self);
            return SCRIPT_CONTINUE;
        }
        if ((toLower(locSpawnLocation.area)).startsWith("mustafar") && intDroidType == DROID_PROBOT)
        {
            sendSystemMessage(objPlayer, new string_id("mission/mission_generic", "no_seek_mustafar"));
            finishTracking(self);
            return SCRIPT_CONTINUE;
        }
        if (intDroidType != DROID_PROBOT && !locSpawnLocation.area.equals(strHomePlanet))
        {
            sendSystemMessage(objPlayer, new string_id("mission/mission_generic", "target_not_on_planet"));
            finishTracking(self);
            return SCRIPT_CONTINUE;
        }
        if (report != null)
        {
            if (report.getBoolean("inactive"))
            {
                sendSystemMessage(objPlayer, new string_id("mission/mission_generic", "player_target_inactive"));
            }
            if (report.getBoolean("building"))
            {
                // CellObject::isAllowed checks combat flags before exempting the owner from the access list.
                boolean owner = objPlayer.equals(report.getObjId("buildingOwner"));
                boolean isPublic = owner || report.getBoolean("public");
                String[] entries = owner ? null : report.getStringArray("entries");
                if (bountyDroidEntryDenied(objPlayer, isPublic, report.getBoolean("allowFlagged"), entries))
                {
                    sendSystemMessage(objPlayer, new string_id("mission/mission_generic", "player_target_inaccessible"));
                }
            }
        }
        if (intDroidType == DROID_PROBOT)
        {
            reportWaypoint(self, objPlayer, locSpawnLocation);
            if (report != null && report.getBoolean("yacht"))
            {
                sendSystemMessage(objPlayer, "Your target is aboard a Sorosuub Luxury Yacht and cannot be attacked.", null);
            }
            if (report != null && report.getBoolean("borrowed"))
            {
                sendSystemMessage(objPlayer, "Your target is aboard someone else's ship and cannot be attacked for this bounty.", null);
            }
            String strTargetLocation = "target_located_" + locSpawnLocation.area;
            string_id strSpam = new string_id("mission/mission_generic", strTargetLocation);
            sendSystemMessage(objPlayer, strSpam);
            messageTo(self, "probe_Droid_Response", params, fltTrackSpeed, true);
        }
        else
        {
            int intTrackType = params.getInt("intTrackType");
            if (report != null && intTrackType == DROID_TRACK_TARGET && spaceReport(locSpawnLocation))
            {
                updateMissionWaypoint(self, new location(0, 0, 0, locSpawnLocation.area));
                if (!utils.hasScriptVar(self, "spaceSeekerTracking"))
                {
                    utils.setScriptVar(self, "spaceSeekerTracking", 1);
                    spaceTrackingNotice(objPlayer);
                }
                messageTo(self, "probe_Droid_Response", params, fltTrackSpeed, true);
                return SCRIPT_CONTINUE;
            }
            reportWaypoint(self, objPlayer, locSpawnLocation);
            if (intTrackType == DROID_TRACK_TARGET)
            {
                if (intTracksLeft > 0)
                {
                    string_id strSpam = new string_id("mission/mission_generic", "target_continue_tracking");
                    sendSystemMessage(objPlayer, strSpam);
                }
            }
            else if (intTrackType == DROID_FIND_TARGET)
            {
                if (hasObjVar(objMissionData, "strTargetName"))
                {
                    String msg = utils.packStringId(new string_id("mission/mission_generic", "seeker_droid_seek_target"));
                    msg += " " + getStringObjVar(objMissionData, "strTargetName");
                    sendSystemMessage(objPlayer, msg, null);
                }
            }
            messageTo(self, "probe_Droid_Response", params, fltTrackSpeed, true);
        }
        return SCRIPT_CONTINUE;
    }
    public int moveTarget(obj_id self, dictionary params) throws InterruptedException
    {
        int sequence = utils.getIntScriptVar(self, "moveTargetSequence");
        if (params.getInt("moveTargetSequence") != sequence)
        {
            return SCRIPT_CONTINUE;
        }
        if (hasObjVar(self, "intTargetSpawned"))
        {
            return SCRIPT_CONTINUE;
        }
        debugServerConsoleMsg(self, "Moving Target");
        final int MOVEMENT_RATE_PER_SECOND = 1;
        final int MOVEMENT_RATE_MIN_CALLBACK = 40;
        final int MOVEMENT_RATE_MAX_CALLBACK = 75;
        int intDelay = rand(MOVEMENT_RATE_MIN_CALLBACK, MOVEMENT_RATE_MAX_CALLBACK);
        obj_id objMissionData = getMissionData(self);
        int intMissionDifficulty = getIntObjVar(objMissionData, "intBountyDifficulty");
        float fltMovementRate = MOVEMENT_RATE_PER_SECOND + intMissionDifficulty;
        float fltOffPlanetChance = intMissionDifficulty * 30;
        if (hasObjVar(self, "intMovedOffPlanet"))
        {
            fltOffPlanetChance = 0;
        }
        if (fltMovementRate > 4)
        {
            fltMovementRate = 4;
        }
        float fltDelay;
        location locSpawnLocation = getLocationObjVar(self, "locSpawnLocation");
        if (!hasObjVar(self, "locDestination"))
        {
            int intRoll = rand(1, 100);
            if ((intRoll < fltOffPlanetChance) && (hasStarPort(locSpawnLocation)))
            {
                String strNewPlanet = PLANETS[rand(0, PLANETS.length - 1)];
                location locDestination = locations.getBountyLocation(strNewPlanet);
                setObjVar(self, "locSpawnLocation", locDestination);
                setObjVar(self, "intMovedOffPlanet", 1);
                fltDelay = rand(30, 120);
            }
            else 
            {
                if(isValidLocation(locSpawnLocation)) {
                    location locDestination = locations.getBountyLocation(locSpawnLocation.area);
                    setObjVar(self, "locDestination", locDestination);
                    fltDelay = rand(100, 300);
                }
                else{
                    return SCRIPT_CONTINUE;
                }
            }
        }
        else 
        {
            location locDestination = getLocationObjVar(self, "locDestination");
            float fltDistance = 0;
            float fltTime = params.getFloat("fltTime");
            fltDistance = fltMovementRate * fltTime;
            locSpawnLocation = locations.moveLocationTowardsLocation(locSpawnLocation, locDestination, fltDistance);
            setObjVar(self, "locSpawnLocation", locSpawnLocation);
            fltDistance = getDistance(locDestination, locSpawnLocation);
            if (fltDistance < 128)
            {
                setObjVar(self, "locSpawnLocation", locDestination);
                locSpawnLocation = (location)locDestination.clone();
                removeObjVar(self, "locDestination");
            }
            setupSpawn(self, locSpawnLocation);
            fltDelay = rand(MOVEMENT_RATE_MIN_CALLBACK, MOVEMENT_RATE_MAX_CALLBACK);
        }
        dictionary dctParams = new dictionary();
        dctParams.put("fltTime", fltDelay);
        sequence = sequence + 1;
        utils.setScriptVar(self, "moveTargetSequence", sequence);
        dctParams.put("moveTargetSequence", sequence);
        messageTo(self, "moveTarget", dctParams, fltDelay, false);
        return SCRIPT_CONTINUE;
    }
    public int stopTracking(obj_id self, dictionary params) throws InterruptedException
    {
        finishTracking(self);
        return SCRIPT_CONTINUE;
    }
    public int halfwayNotification(obj_id self, dictionary params) throws InterruptedException
    {
        if ((params == null) || (params.isEmpty()))
        {
            return SCRIPT_CONTINUE;
        }
        obj_id objPlayer = params.getObjId("objPlayer");
        string_id strSpam = new string_id("mission/mission_generic", "seeker_droid_standby");
        sendSystemMessage(objPlayer, strSpam);
        return SCRIPT_CONTINUE;
    }
}

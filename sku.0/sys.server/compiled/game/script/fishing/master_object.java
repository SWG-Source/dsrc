package script.fishing;

import script.dictionary;
import script.library.fishing;
import script.library.fishing_leaderboard;
import script.library.fishing_records;
import script.library.utils;
import script.obj_id;

public class master_object extends script.base_script {

    public master_object()
    {
    }

    public static final String OBJVAR_LEADERBOARD_UPDATE_TIME = "leaderboards_last_updated";
    public static final String OBJVAR_CONTROLLER_SETUP_TIME = "master_fishing_object_created";

    public int OnAttach(obj_id self) throws InterruptedException {
        messageTo(self, "handleControllerInitialization", null, 120f, true);
        return SCRIPT_CONTINUE;
    }

    public int OnInitialize(obj_id self) throws InterruptedException {
        messageTo(self, "handleControllerInitialization", null, 120f, true);
        return SCRIPT_CONTINUE;
    }

    // Make sure CSRs can't take the master object on a stroll down Amidala's Beach when they should be home doing their homework
    public int OnAboutToBeTransferred(obj_id self, obj_id destContainer, obj_id transferer) throws InterruptedException {
        sendSystemMessageTestingOnly(transferer, "You cannot move this item!");
        return SCRIPT_OVERRIDE;
    }

    /**
     * handleControllerInitialization
     * Handles the setup of the controller and triggers updates to critical functions
     */
    public int handleControllerInitialization(obj_id self, dictionary params) throws InterruptedException {

        setName(self, "Master Fishing Object");
        fishing_records.seed(self);
        if (!hasMessageTo(self, "refreshFishingTravel")) {
            refreshFishingTravel(self, null);
        }
        if ((!hasObjVar(self, OBJVAR_CONTROLLER_SETUP_TIME) || !isIdValid(fishing.getMasterFishingObject()))
                && !hasMessageTo(self, "handleSetupMasterFishingObject")) {
            messageTo(self, "handleSetupMasterFishingObject", null, 20f, true);
        }
        // Close any period that ended while the server was down, then wait for the next Thursday 19:00 GMT.
        if (!hasMessageTo(self, "handleWeeklyUpdateLeaderboards")) {
            handleWeeklyUpdateLeaderboards(self, null);
        }
        return SCRIPT_CONTINUE;
    }

    /**
     * handleSetupMasterFishingObject
     * Restore the planet reference at startup. Initialize catch counters only on a fresh master.
     */
    public int handleSetupMasterFishingObject(obj_id self, dictionary params) throws InterruptedException {
        if (!self.isAuthoritative())
            return SCRIPT_CONTINUE;
        // A restored master can retain every catch while the planet reference is missing.
        obj_id planet = getPlanetByName("tatooine");
        obj_id registered = isIdValid(planet) ? getObjIdObjVar(planet, fishing.OBJVAR_PLANET_OBJECT_REFERENCE) : null;
        if (isIdValid(registered) && !self.equals(registered))
            return SCRIPT_CONTINUE;
        if (!isIdValid(planet) || (!isIdValid(registered) && !setObjVar(planet, fishing.OBJVAR_PLANET_OBJECT_REFERENCE, self))) {
            if (!hasMessageTo(self, "handleSetupMasterFishingObject"))
                messageTo(self, "handleSetupMasterFishingObject", null, 1, false);
            return SCRIPT_CONTINUE;
        }
        if (hasObjVar(self, fishing.OBJVAR_ELUSIVE_FISH_COUNT_TABLE_MADE)) {
            return SCRIPT_CONTINUE;
        }
        setObjVar(self, OBJVAR_CONTROLLER_SETUP_TIME, getCalendarTime());
        String[] elusiveFishTable = dataTableGetStringColumn(fishing.ELUSIVE_FISH_TABLE, "fish");
        for (String fish : elusiveFishTable) {
            setObjVar(self, fishing.OBJVAR_ELUSIVE_FISH_COUNT_TABLE_TREE+fish, 0);
        }
        setObjVar(self, fishing.OBJVAR_ELUSIVE_FISH_COUNT_TOTAL, 0);
        setObjVar(self, fishing.OBJVAR_ELUSIVE_FISH_COUNT_TABLE_MADE, 1);
        LOG("fishing", "Created Master Fishing Object ("+ self +") and completed setupMasterFishingObject.");
        return SCRIPT_CONTINUE;
    }

    public int handleReadElusiveFish(obj_id self, dictionary params) throws InterruptedException {
        dictionary rows = new dictionary();
        int count = getIntObjVar(self, fishing.OBJVAR_ELUSIVE_FISH_LEADERBOARD_COUNT_TOTAL);
        rows.put("count", count);
        for (int i = 0; i < count; i++) {
            rows.put("entry" + i, getStringArrayObjVar(self, fishing.OBJVAR_ELUSIVE_FISH_LEADERBOARD_TREE + i));
        }
        messageTo(params.getObjId("viewer"), "handleElusiveList", rows, 0, false);
        return SCRIPT_CONTINUE;
    }

    /**
     * handleWeeklyUpdateLeaderboards
     * Called when it is time to update all of the fishing leaderboards (does not include elusive fish as that is lifetime per galaxy)
     */
    public int handleWeeklyUpdateLeaderboards(obj_id self, dictionary params) throws InterruptedException {
        int wait = fishing_leaderboard.update(self);
        setObjVar(self, OBJVAR_LEADERBOARD_UPDATE_TIME, getCalendarTime());
        messageTo(self, "handleWeeklyUpdateLeaderboards", null, Math.max(wait, 1), false);
        return SCRIPT_CONTINUE;
    }

    public int handleFishingRecord(obj_id self, dictionary params) throws InterruptedException {
        fishing_records.accept(self, params);
        fishing_leaderboard.score(self, params);
        return SCRIPT_CONTINUE;
    }

    public int handleReadFishingLeaderboard(obj_id self, dictionary params) throws InterruptedException {
        fishing_leaderboard.readView(self, params);
        return SCRIPT_CONTINUE;
    }

    public int handleReadFishingRecords(obj_id self, dictionary params) throws InterruptedException {
        fishing_records.seed(self);
        dictionary rows = fishing_records.records(self);
        rows.put("pair", params.getString("pair"));
        messageTo(params.getObjId("viewer"), "handleFishingRecords", rows, 0, false);
        return SCRIPT_CONTINUE;
    }

    public int refreshFishingTravel(obj_id self, dictionary params) throws InterruptedException {
        if (!self.isAuthoritative())
            return SCRIPT_CONTINUE;
        int weeklyEnd = params != null && params.containsKey("weeklyEnd") ? params.getInt("weeklyEnd") : 0;
        // A startup scan can span the boundary before its next timer is set.
        if (weeklyEnd <= 0)
            weeklyEnd = fishing_leaderboard.lastBoundary(getCalendarTime()) + fishing_leaderboard.WEEK;
        // The two roster services can register after this controller.
        if (isIdValid(getMasterGuildObject()) && isIdValid(getMasterCityObject()))
            fishing_records.refreshTravel(self, weeklyEnd);
        int now = getCalendarTime();
        int end = fishing_leaderboard.lastBoundary(now);
        dictionary ready = utils.getDictionaryScriptVar(self, fishing_records.TRAVEL_SNAPSHOT);
        int nextEnd = end + fishing_leaderboard.WEEK;
        int next = nextEnd - now;
        if (ready == null || ready.getInt("end") != end) {
            next = Math.min(next, 10);
            // A failed weekly sample still belongs to the same Thursday on retry.
            nextEnd = weeklyEnd;
        }
        if (!hasMessageTo(self, "refreshFishingTravel")) {
            dictionary timer = new dictionary();
            timer.put("weeklyEnd", nextEnd);
            messageTo(self, "refreshFishingTravel", timer, next, false);
        }
        return SCRIPT_CONTINUE;
    }

    public int requestFishingTravel(obj_id self, dictionary params) throws InterruptedException {
        dictionary result = new dictionary();
        // Supply one complete local registry snapshot, preserving repeated IDs.
        // Existing individual point queries keep their original two-count reply.
        if (params.containsKey("requestId")) {
            obj_id target = params.getObjId("requester");
            boolean cityList = params.getBoolean("cityList");
            if (!self.isAuthoritative() || self != fishing.getMasterFishingObject() ||
                    !params.containsKey("cityList") || !isIdValid(target) ||
                    target != (cityList ? getMasterCityObject() : getMasterGuildObject()))
                return SCRIPT_CONTINUE;
            dictionary ready = utils.getDictionaryScriptVar(self, fishing_records.TRAVEL_SNAPSHOT);
            int end = fishing_leaderboard.lastBoundary(getCalendarTime());
            if (ready == null || ready.getInt("end") != end || params.getInt("end") != end ||
                    !ready.containsKey("count"))
                return SCRIPT_CONTINUE;
            int[] ids = getIntArrayObjVar(self, cityList ? "fishing.travel.city" : "fishing.travel.guild");
            int count = ready.getInt("count");
            if ((ids == null ? 0 : ids.length) != count)
                return SCRIPT_CONTINUE;
            // Keep weekly winners separate from the repeatable record and ELUSIVE points.
            int[] winners = fishing_leaderboard.travelWinners(self, cityList, end);
            if (winners == null)
                return SCRIPT_CONTINUE;
            result.put("winnerCount", winners.length);
            if (winners.length > 0)
                result.put("winners", winners);
            result.put("source", self);
            result.put("requester", target);
            result.put("requestId", params.getInt("requestId"));
            result.put("cityList", cityList);
            result.put("end", end);
            result.put("count", count);
            if (count > 0)
                result.put("awards", ids);
            messageTo(target, "handleFishingTravelPoints", result, 0, false);
            return SCRIPT_CONTINUE;
        }
        result.put("guildPoints", fishing_records.points(self, "guild", params.getInt("guildId")));
        result.put("cityPoints", fishing_records.points(self, "city", params.getInt("cityId")));
        messageTo(params.getObjId("requester"), "handleFishingTravelPoints", result, 0, false);
        return SCRIPT_CONTINUE;
    }
}

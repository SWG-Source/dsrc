package script.terminal;

import script.dictionary;
import script.location;
import script.library.restuss_event;
import script.library.faction_perk;
import script.library.gcw;
import script.library.ai_lib;
import script.library.atmospheric_flight;
import script.library.factions;
import script.library.group;
import script.library.pvp;
import script.library.sui;
import script.library.utils;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.string_id;

public class terminal_gcw_qa extends script.base_script
{
    public static final String TEMPLATE = "object/tangible/terminal/terminal_gcw_qa.iff";
    public static final String PAGE = "gcwQaFrog.page";
    private static final String BF_ACTION = "gcwQaFrog.battlefieldAction";
    private static final String BF_SESSION = "battlefield.massassiQa";
    private static final String BF_REQUEST = "gcwQaFrog.battlefieldRequest";
    private static final String BF_PLAYER = "gcwQaFrog.battlefieldPlayer";
    private static final String MASSASSI = "massassi_isle";
    private static final String FACTION = "gcwQaFrog.faction";
    private static final String[] MENUS = { "Rebel Bases", "Imperial Bases", "City Invasions", "Battlefields", "Restuss - Airspace Status", "Restuss - Communication Arrays" };
    private static final String[] ARRAY_NAMES = { "North", "East", "South", "West" };
    private static final location[] ARRAY_LOCATIONS = {
        new location(5361, 80, 5763, "rori"), new location(5435, 80, 5620, "rori"),
        new location(5255, 80, 5533, "rori"), new location(5169, 80, 5681, "rori")
    };
    private static final String[] CITIES = { gcw.CITY_BESTINE, gcw.CITY_DEARIC, gcw.CITY_KEREN };
    private static final String[] SEQUENCERS = { gcw.GCW_SEQUENCER_BESTINE, gcw.GCW_SEQUENCER_DEARIC, gcw.GCW_SEQUENCER_KEREN };
    private static final String[] BASES = {
        "Forward Outpost", "Field Hospital", "Tactical Center", "Detachment Headquarters", "HQ S05 (experimental)"
    };
    private static final String[][] DEFENSES = {
        { "Small Block Turret", "turret/block_sm_deed.iff" },
        { "XG Mine", "minefield/mine_xg.iff" },
        { "DRX-55 Mine", "minefield/mine_drx55.iff" },
        { "SR-88 Cryo-mine", "minefield/mine_sr88.iff" }
    };
    private static final String[] DEEDS = buildDeedMenu();

    private static String[] buildDeedMenu()
    {
        String[] entries = new String[BASES.length * 2 + DEFENSES.length];
        for (int index = 0; index < BASES.length; index++)
        {
            entries[index * 2] = BASES[index];
            entries[index * 2 + 1] = "Special Forces " + BASES[index];
        }
        for (int index = 0; index < DEFENSES.length; index++)
        {
            entries[BASES.length * 2 + index] = DEFENSES[index][0];
        }
        return entries;
    }

    private static String deedTemplate(int row, String faction)
    {
        if (row >= BASES.length * 2)
        {
            return "object/tangible/deed/faction_perk/" + DEFENSES[row - BASES.length * 2][1];
        }
        int baseNumber = row / 2 + 1;
        String variant = row % 2 == 1 ? "_pvp" : "";
        return "object/tangible/deed/faction_perk/hq/hq_s0" + baseNumber + "_" + faction + variant + ".iff";
    }

    public static boolean canUse(obj_id player) throws InterruptedException
    {
        return isIdValid(player) && isPlayer(player) && isGod(player) && getGodLevel(player) >= 50;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        if (canUse(player) && utils.isNestedWithin(self, player))
        {
            menu.addRootMenu(menu_info_types.ITEM_USE, new string_id("", ""));
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != menu_info_types.ITEM_USE || !canUse(player) || !utils.isNestedWithin(self, player))
        {
            return SCRIPT_CONTINUE;
        }

        if (utils.hasScriptVar(player, PAGE))
        {
            int oldPage = utils.getIntScriptVar(player, PAGE);
            utils.removeScriptVar(player, PAGE);
            utils.removeScriptVar(player, FACTION);
            forceCloseSUIPage(oldPage);
        }

        int page = sui.listbox(self, player, "Choose supplies or manage a GCW event.",
            sui.OK_CANCEL, "GCW Frog", MENUS, "handleFactionSelection", true, false);
        if (page >= 0)
        {
            utils.setScriptVar(player, PAGE, page);
        }
        return SCRIPT_CONTINUE;
    }

    public int handleFactionSelection(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = params == null ? null : sui.getPlayerId(params);
        if (!isCurrentPage(player, params))
        {
            return SCRIPT_CONTINUE;
        }
        utils.removeScriptVar(player, PAGE);
        int row = sui.getListboxSelectedRow(params);
        if (!canUse(player) || !utils.isNestedWithin(self, player) ||
            sui.getIntButtonPressed(params) != sui.BP_OK || row < 0 || row >= MENUS.length)
        {
            return SCRIPT_CONTINUE;
        }

        if (row == 5)
        {
            showRestussArrays(self, player);
            return SCRIPT_CONTINUE;
        }
        if (row == 4)
        {
            obj_id ship = atmospheric_flight.getActiveShipForPlayer(player);
            location point = getWorldLocation(isIdValid(ship) ? ship : player);
            String status;
            if (point == null || !"rori".equals(point.area))
                status = "Check Restuss airspace from Rori.";
            else if (getRegion("rori", restuss_event.PVP_REGION_NAME) == null)
                status = "Restuss PvP region is inactive. Airspace restrictions are off.";
            else if (!atmospheric_flight.isRestussAirspace(point))
                status = "Restuss PvP region is active. You are outside it.";
            else if (!isIdValid(ship))
                status = "Restuss PvP region is active. You are inside it on the ground.";
            else
            {
                String failure = atmospheric_flight.restussLandingFailure(ship, point);
                status = "Inside Restuss at " + Math.round(point.y - getHeightAtLocation(point.x, point.z)) +
                    " m above terrain. " + (failure == null ? "Restuss landing checks passed." : failure);
            }
            sendSystemMessageTestingOnly(player, status);
            return SCRIPT_CONTINUE;
        }
        if (row == 3)
        {
            int page = sui.listbox(self, player,
                "Solo QA moves you to your faction spawn for 15 minutes. Start on foot outside combat. No match rewards.",
                sui.OK_CANCEL, "Battlefields - Massassi Isle", new String[]{"Refresh status", "Start solo QA", "End my solo QA"},
                "handleMassassiSelection", true, false);
            if (page >= 0)
                utils.setScriptVar(player, PAGE, page);
            return SCRIPT_CONTINUE;
        }
        if (row == 2)
        {
            int cityPage = sui.listbox(self, player, "Visit the city first. A QA override ends the current event for everyone in that city.",
                sui.OK_CANCEL, "City Invasions", new String[]{"Bestine (Tatooine)", "Dearic (Talus)", "Keren (Naboo)"},
                "handleCitySelection", true, false);
            if (cityPage >= 0)
                utils.setScriptVar(player, PAGE, cityPage);
            return SCRIPT_CONTINUE;
        }
        int page = sui.listbox(self, player, "Choose a base deed, turret or mine. Stock the HQ minefield through Donate > Deed, then check Defense Status.",
            sui.OK_CANCEL, MENUS[row], DEEDS, "handleBaseDeed", true, false);
        if (page >= 0)
        {
            utils.setScriptVar(player, PAGE, page);
            utils.setScriptVar(player, FACTION, row == 0 ? "rebel" : "imperial");
        }
        return SCRIPT_CONTINUE;
    }

    private boolean readyForMassassi(obj_id player) throws InterruptedException
    {
        return isPlayerConnected(player) && isInWorldCell(player) && getTopMostContainer(player) == player &&
            !isSpaceScene() && !isDead(player) && !isIncapacitated(player) && !ai_lib.isInCombat(player) &&
            !group.isGrouped(player) && (factions.isRebel(player) || factions.isImperial(player)) &&
            hasScript(player, "systems.gcw.player_pvp") && !utils.hasScriptVar(player, "battlefield.active") &&
            !utils.hasScriptVar(player, "battlefield.queue") && !utils.hasScriptVar(player, "battlefield.invited") &&
            !utils.hasScriptVar(player, "battlefield.invitation.controller");
    }

    public int handleMassassiSelection(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = params == null ? null : sui.getPlayerId(params);
        if (!isCurrentPage(player, params))
            return SCRIPT_CONTINUE;
        utils.removeScriptVar(player, PAGE);
        int action = sui.getListboxSelectedRow(params);
        if (!canUse(player) || !utils.isNestedWithin(self, player) ||
            sui.getIntButtonPressed(params) != sui.BP_OK || action < 0 || action > 2)
            return SCRIPT_CONTINUE;
        if (action == 1 && !readyForMassassi(player))
        {
            sendSystemMessageTestingOnly(player, "Use a Rebel or Imperial character outdoors, on foot, ungrouped and outside combat and battlefield queues.");
            return SCRIPT_CONTINUE;
        }
        if (utils.hasScriptVar(self, BF_REQUEST))
        {
            sendSystemMessageTestingOnly(player, "Waiting for the battlefield controller.");
            return SCRIPT_CONTINUE;
        }
        int request = getClusterWideData("pvp", MASSASSI, false, self);
        utils.setScriptVar(self, BF_REQUEST, request);
        utils.setScriptVar(self, BF_PLAYER, player);
        utils.setScriptVar(self, BF_ACTION, action);
        dictionary timeout = new dictionary();
        timeout.put("request", request);
        timeout.put("status", "Massassi Isle did not respond. Check the battlefield controller and try again.");
        if (!messageTo(self, "showBattlefieldQaStatus", timeout, 10.0f, false))
            showBattlefieldQaStatus(self, timeout);
        return SCRIPT_CONTINUE;
    }

    public int OnClusterWideDataResponse(obj_id self, String manager, String name, int request,
        String[] keys, dictionary[] data, int lockKey) throws InterruptedException
    {
        if (!"pvp".equals(manager) || !MASSASSI.equals(name) || !utils.hasScriptVar(self, BF_REQUEST) ||
            request != utils.getIntScriptVar(self, BF_REQUEST))
            return SCRIPT_CONTINUE;

        dictionary query = new dictionary();
        query.put("request", request);
        query.put("frog", self);
        obj_id player = utils.getObjIdScriptVar(self, BF_PLAYER);
        int action = utils.getIntScriptVar(self, BF_ACTION);
        if (!canUse(player) || !utils.isNestedWithin(self, player) || (action == 1 && !readyForMassassi(player)))
        {
            query.put("status", "Battlefield request cancelled. Check your character and try again.");
            return showBattlefieldQaStatus(self, query);
        }
        query.put("action", action);
        query.put("player", player);
        query.put("name", getName(player));
        query.put("faction", factions.getFactionFlag(player));
        query.put("deadline", getCalendarTime() + 8);
        if (keys != null && keys.length == 1 && MASSASSI.equals(keys[0]) &&
            data != null && data.length == 1 && data[0] != null)
        {
            obj_id controller = data[0].getObjId("battlefield");
            if (isIdValid(controller) && messageTo(controller, "getMassassiQaStatus", query, 0.0f, false))
                return SCRIPT_CONTINUE;
        }
        query.put("status", "No registered Massassi Isle battlefield controller is available.");
        return showBattlefieldQaStatus(self, query);
    }

    public int showBattlefieldQaStatus(obj_id self, dictionary params) throws InterruptedException
    {
        // A newer request, the reply or the timeout may already have superseded this message.
        if (!utils.hasScriptVar(self, BF_REQUEST) || params.getInt("request") != utils.getIntScriptVar(self, BF_REQUEST))
            return SCRIPT_CONTINUE;
        obj_id player = utils.getObjIdScriptVar(self, BF_PLAYER);
        utils.removeScriptVar(self, BF_REQUEST);
        utils.removeScriptVar(self, BF_PLAYER);
        int action = utils.getIntScriptVar(self, BF_ACTION);
        utils.removeScriptVar(self, BF_ACTION);
        if (!canUse(player) || !utils.isNestedWithin(self, player))
            return SCRIPT_CONTINUE;
        if (action == 1 && params.containsKey("spawn"))
        {
            obj_id controller = params.getObjId("controller");
            if (!readyForMassassi(player) || factions.getFactionFlag(player) != params.getInt("faction") ||
                getCalendarTime() > params.getInt("deadline") || !messageTo(controller, "confirmMassassiQa", params, 0, false))
            {
                sendSystemMessageTestingOnly(player, "Massassi Isle start cancelled.");
                return SCRIPT_CONTINUE;
            }
            utils.setScriptVar(player, BF_SESSION, params.getInt("request"));
            utils.setScriptVar(player, "battlefield.active", controller);
            sendSystemMessageTestingOnly(player, params.getString("status"));
            pvp.battlefieldWarp(player, params.getLocation("spawn"));
            return SCRIPT_CONTINUE;
        }
        sendSystemMessageTestingOnly(player, params.getString("status"));
        if (action == 0 && isInWorldCell(player) && getTopMostContainer(player) == player && !isSpaceScene())
        {
            boolean blocked = atmospheric_flight.battlefieldBlocksShipFire(player);
            sendSystemMessageTestingOnly(player, blocked ?
                "Ground check here - battlefield protection blocks incoming ship fire." :
                "Ground check here - outside battlefield protection. Normal combat rules apply.");
        }
        return SCRIPT_CONTINUE;
    }

    public int handleCitySelection(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = params == null ? null : sui.getPlayerId(params);
        if (!isCurrentPage(player, params))
            return SCRIPT_CONTINUE;
        utils.removeScriptVar(player, PAGE);
        int row = sui.getListboxSelectedRow(params);
        if (!canUse(player) || !utils.isNestedWithin(self, player) ||
            sui.getIntButtonPressed(params) != sui.BP_OK || row < 0 || row >= CITIES.length)
            return SCRIPT_CONTINUE;

        obj_id city = utils.stringToObjId(SEQUENCERS[row]);
        if (!isIdValid(city) || !exists(city) || !city.isAuthoritative() ||
            !hasScript(city, "systems.gcw.gcw_city") || !CITIES[row].equals(gcw.getCityFromTable(city)))
        {
            sendSystemMessageTestingOnly(player, "No local invasion controller for " + CITIES[row] + ". Move to the city center and retry.");
            return SCRIPT_CONTINUE;
        }
        dictionary request = new dictionary();
        request.put("player", player);
        request.put("frog", self);
        if (!messageTo(city, "openGcwQaMenu", request, 0.0f, false))
            sendSystemMessageTestingOnly(player, "The invasion controller did not accept the request.");
        return SCRIPT_CONTINUE;
    }

    public int handleBaseDeed(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = params == null ? null : sui.getPlayerId(params);
        if (!isCurrentPage(player, params))
        {
            return SCRIPT_CONTINUE;
        }
        String faction = utils.getStringScriptVar(player, FACTION);
        utils.removeScriptVar(player, PAGE);
        utils.removeScriptVar(player, FACTION);
        int row = sui.getListboxSelectedRow(params);
        if (!canUse(player) || !utils.isNestedWithin(self, player) ||
            sui.getIntButtonPressed(params) != sui.BP_OK || row < 0 || row >= DEEDS.length ||
            (!"rebel".equals(faction) && !"imperial".equals(faction)))
        {
            return SCRIPT_CONTINUE;
        }

        obj_id inventory = utils.getInventoryContainer(player);
        if (!isIdValid(inventory) || getVolumeFree(inventory) < 1)
        {
            sendSystemMessageTestingOnly(player, "Make room in your inventory before issuing a deed.");
            return SCRIPT_CONTINUE;
        }
        String template = deedTemplate(row, faction);
        obj_id deed = createObject(template, inventory, "");
        if (!isIdValid(deed))
        {
            sendSystemMessageTestingOnly(player, "The deed could not be issued.");
            return SCRIPT_CONTINUE;
        }
        if (!setOwner(deed, player))
        {
            destroyObject(deed);
            sendSystemMessageTestingOnly(player, "The deed could not be assigned to you.");
            return SCRIPT_CONTINUE;
        }
        // Match the faction and declared metadata in the recruiter catalog.
        setObjVar(deed, faction_perk.VAR_FACTION, faction);
        setObjVar(deed, faction_perk.VAR_DECLARED, 1);
        attachScript(deed, faction_perk.SCRIPT_FACTION_ITEM);
        if (!hasScript(deed, faction_perk.SCRIPT_FACTION_ITEM))
        {
            destroyObject(deed);
            sendSystemMessageTestingOnly(player, "The deed could not be initialized.");
            return SCRIPT_CONTINUE;
        }
        CustomerServiceLog("qaTool", "GCW Frog: " + player + " issued " + template + " (" + deed + ").");
        sendSystemMessageTestingOnly(player, "Issued " + (faction.equals("rebel") ? "Rebel " : "Imperial ") + DEEDS[row] + " deed.");
        return SCRIPT_CONTINUE;
    }

    private boolean restussAvailable(obj_id player) throws InterruptedException
    {
        if ("rori".equals(getCurrentSceneName()) && getRegion("rori", restuss_event.PVP_REGION_NAME) != null)
            return true;
        sendSystemMessageTestingOnly(player, "Use this on Rori while the Restuss PvP event is active.");
        return false;
    }

    private obj_id findArray(int index) throws InterruptedException
    {
        obj_id array = getFirstObjectWithTemplate(ARRAY_LOCATIONS[index], 5.0f, "object/tangible/quest/restuss_comm_array.iff");
        return isIdValid(array) && exists(array) && hasScript(array, "theme_park.restuss_event.comm_array") ? array : null;
    }

    private void showRestussArrays(obj_id self, obj_id player) throws InterruptedException
    {
        if (!restussAvailable(player))
            return;
        String[] choices = new String[ARRAY_NAMES.length * 2];
        for (int i = 0; i < ARRAY_NAMES.length; ++i)
        {
            obj_id array = findArray(i);
            String owner = isIdValid(array) ? getStringObjVar(array, "faction") : "unavailable";
            location point = ARRAY_LOCATIONS[i];
            String label = ARRAY_NAMES[i] + " (" + (int)point.x + ", " + (int)point.z + ") [" + owner + "] - ";
            choices[2 * i] = label + "Set Rebel";
            choices[2 * i + 1] = label + "Set Imperial";
        }
        int page = sui.listbox(self, player,
            "Replace one array's banner and defenders. Current owner in brackets. No hack or quest credit.",
            sui.OK_CANCEL, "Restuss - Communication Arrays", choices, "handleRestussArray", true, false);
        if (page >= 0)
            utils.setScriptVar(player, PAGE, page);
    }

    public int handleRestussArray(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = params == null ? null : sui.getPlayerId(params);
        if (!isCurrentPage(player, params))
            return SCRIPT_CONTINUE;
        utils.removeScriptVar(player, PAGE);
        int row = sui.getListboxSelectedRow(params);
        if (!canUse(player) || !utils.isNestedWithin(self, player) || sui.getIntButtonPressed(params) != sui.BP_OK ||
            row < 0 || row >= ARRAY_NAMES.length * 2 || !restussAvailable(player))
            return SCRIPT_CONTINUE;

        int index = row / 2;
        obj_id array = findArray(index);
        String label = ARRAY_NAMES[index] + " Restuss array";
        if (!isIdValid(array))
        {
            sendSystemMessageTestingOnly(player, label + " is unavailable. Move closer and retry.");
            return SCRIPT_CONTINUE;
        }
        if (utils.hasScriptVar(array, "beingHacked") || utils.hasScriptVar(array, "cantHack"))
        {
            sendSystemMessageTestingOnly(player, label + " has a hack or cooldown in progress.");
            return SCRIPT_CONTINUE;
        }
        boolean rebel = row % 2 == 0;
        String side = rebel ? "Rebel" : "Imperial";
        if (side.equals(getStringObjVar(array, "faction")))
        {
            sendSystemMessageTestingOnly(player, label + " is already " + side + ".");
            return SCRIPT_CONTINUE;
        }
        String table = getStringObjVar(array, rebel ? "spawn_table_rebel" : "spawn_table_imperial");
        int count = table == null || table.isEmpty() ? 0 : dataTableGetNumRows(table);
        String previous = getStringObjVar(array, rebel ? "spawn_table_imperial" : "spawn_table_rebel");
        if (count < 2 || previous == null || previous.isEmpty() || dataTableGetNumRows(previous) != count)
        {
            sendSystemMessageTestingOnly(player, label + " has an unexpected spawn table. No change made.");
            return SCRIPT_CONTINUE;
        }
        // Only remove this array's own children. Old respawn messages compare the slot ID.
        for (int slot = 0; slot < count; ++slot)
        {
            String key = "spawned" + slot;
            if (!hasObjVar(array, key))
                continue;
            obj_id child = getObjIdObjVar(array, key);
            if (isIdValid(child) && exists(child) && getObjIdObjVar(child, "mom") == array)
                destroyObject(child);
            utils.removeObjVar(array, key);
        }
        utils.setObjVar(array, "faction", side);
        messageTo(array, rebel ? "beginSpawnRebel" : "beginSpawnImperial", null, 0.0f, false);
        sendSystemMessageTestingOnly(player, label + " switched to " + side + ". Spawning defenders.");
        return SCRIPT_CONTINUE;
    }

    private boolean isCurrentPage(obj_id player, dictionary params) throws InterruptedException
    {
        return params != null && isIdValid(player) && utils.hasScriptVar(player, PAGE) &&
            params.getInt("pageId") == utils.getIntScriptVar(player, PAGE);
    }
}

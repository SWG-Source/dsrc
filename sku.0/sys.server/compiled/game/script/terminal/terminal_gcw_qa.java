package script.terminal;

import script.dictionary;
import script.library.faction_perk;
import script.library.sui;
import script.library.utils;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.string_id;

public class terminal_gcw_qa extends script.base_script
{
    public static final String TEMPLATE = "object/tangible/terminal/terminal_gcw_qa.iff";
    private static final String PAGE = "gcwQaFrog.page";
    private static final String FACTION = "gcwQaFrog.faction";
    private static final String[] FACTIONS = { "Rebel Bases", "Imperial Bases" };
    private static final String[] DEEDS = { "Forward Outpost", "Special Forces Forward Outpost", "Small Block Turret" };
    private static final int SPECIAL_FORCES_OUTPOST = 1;
    private static final int SMALL_BLOCK_TURRET = 2;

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

        int page = sui.listbox(self, player, "Choose a faction to see its available base deeds.",
            sui.OK_CANCEL, "GCW Frog", FACTIONS, "handleFactionSelection", true, false);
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
            sui.getIntButtonPressed(params) != sui.BP_OK || row < 0 || row >= FACTIONS.length)
        {
            return SCRIPT_CONTINUE;
        }

        int page = sui.listbox(self, player, "Choose an outpost deed to place, or a turret deed to donate at a standard outpost's HQ terminal.",
            sui.OK_CANCEL, FACTIONS[row], DEEDS, "handleBaseDeed", true, false);
        if (page >= 0)
        {
            utils.setScriptVar(player, PAGE, page);
            utils.setScriptVar(player, FACTION, row == 0 ? "rebel" : "imperial");
        }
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
        String template = row == SMALL_BLOCK_TURRET
            ? "object/tangible/deed/faction_perk/turret/block_sm_deed.iff"
            : "object/tangible/deed/faction_perk/hq/hq_s01_" + faction + (row == SPECIAL_FORCES_OUTPOST ? "_pvp" : "") + ".iff";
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

    private boolean isCurrentPage(obj_id player, dictionary params) throws InterruptedException
    {
        return params != null && isIdValid(player) && utils.hasScriptVar(player, PAGE) &&
            params.getInt("pageId") == utils.getIntScriptVar(player, PAGE);
    }
}

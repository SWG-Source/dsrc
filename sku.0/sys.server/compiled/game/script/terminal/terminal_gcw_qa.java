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

        int page = sui.listbox(self, player, "Choose a base deed, turret or mine. Stock the HQ minefield through Donate > Deed, then check Defense Status.",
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

    private boolean isCurrentPage(obj_id player, dictionary params) throws InterruptedException
    {
        return params != null && isIdValid(player) && utils.hasScriptVar(player, PAGE) &&
            params.getInt("pageId") == utils.getIntScriptVar(player, PAGE);
    }
}

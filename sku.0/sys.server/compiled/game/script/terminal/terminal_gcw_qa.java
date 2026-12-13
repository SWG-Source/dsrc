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
    private static final String[] OUTPOSTS = { "Forward Outpost", "Special Forces Forward Outpost" };

    public static boolean canUse(obj_id player) throws InterruptedException
    {
        return isIdValid(player) && isPlayer(player) && isGod(player) && getGodLevel(player) >= 50;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        if (canUse(player) && utils.isNestedWithin(self, player))
        {
            menu.addRootMenu(menu_info_types.SERVER_MENU1, new string_id("", "Rebel Bases"));
            menu.addRootMenu(menu_info_types.SERVER_MENU2, new string_id("", "Imperial Bases"));
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (!canUse(player) || !utils.isNestedWithin(self, player) ||
            (item != menu_info_types.SERVER_MENU1 && item != menu_info_types.SERVER_MENU2))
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

        boolean rebel = item == menu_info_types.SERVER_MENU1;
        int page = sui.listbox(self, player, "Choose a deed, then use it to place the base through the normal placement flow.",
            sui.OK_CANCEL, rebel ? "Rebel Bases" : "Imperial Bases", OUTPOSTS, "handleBaseDeed", true, false);
        if (page >= 0)
        {
            utils.setScriptVar(player, PAGE, page);
            utils.setScriptVar(player, FACTION, rebel ? "rebel" : "imperial");
        }
        return SCRIPT_CONTINUE;
    }

    public int handleBaseDeed(obj_id self, dictionary params) throws InterruptedException
    {
        if (params == null)
        {
            return SCRIPT_CONTINUE;
        }
        obj_id player = sui.getPlayerId(params);
        if (!isIdValid(player) || !utils.hasScriptVar(player, PAGE) ||
            params.getInt("pageId") != utils.getIntScriptVar(player, PAGE))
        {
            return SCRIPT_CONTINUE;
        }
        String faction = utils.getStringScriptVar(player, FACTION);
        utils.removeScriptVar(player, PAGE);
        utils.removeScriptVar(player, FACTION);
        int row = sui.getListboxSelectedRow(params);
        if (!canUse(player) || !utils.isNestedWithin(self, player) ||
            sui.getIntButtonPressed(params) != sui.BP_OK || row < 0 || row >= OUTPOSTS.length ||
            (!"rebel".equals(faction) && !"imperial".equals(faction)))
        {
            return SCRIPT_CONTINUE;
        }

        obj_id inventory = utils.getInventoryContainer(player);
        if (!isIdValid(inventory) || getVolumeFree(inventory) < 1)
        {
            sendSystemMessageTestingOnly(player, "Make room in your inventory before issuing a base deed.");
            return SCRIPT_CONTINUE;
        }
        String template = "object/tangible/deed/faction_perk/hq/hq_s01_" + faction + (row == 1 ? "_pvp" : "") + ".iff";
        obj_id deed = createObject(template, inventory, "");
        if (!isIdValid(deed))
        {
            sendSystemMessageTestingOnly(player, "The base deed could not be issued.");
            return SCRIPT_CONTINUE;
        }
        if (!setOwner(deed, player))
        {
            destroyObject(deed);
            sendSystemMessageTestingOnly(player, "The base deed could not be assigned to you.");
            return SCRIPT_CONTINUE;
        }
        // Match the faction and declared metadata of both recruiter catalog rows.
        setObjVar(deed, faction_perk.VAR_FACTION, faction);
        setObjVar(deed, faction_perk.VAR_DECLARED, 1);
        attachScript(deed, faction_perk.SCRIPT_FACTION_ITEM);
        if (!hasScript(deed, faction_perk.SCRIPT_FACTION_ITEM))
        {
            destroyObject(deed);
            sendSystemMessageTestingOnly(player, "The base deed could not be initialized.");
            return SCRIPT_CONTINUE;
        }
        CustomerServiceLog("qaTool", "GCW Frog: " + player + " issued " + template + " (" + deed + ").");
        sendSystemMessageTestingOnly(player, "Issued " + (faction.equals("rebel") ? "Rebel " : "Imperial ") + OUTPOSTS[row] + " deed.");
        return SCRIPT_CONTINUE;
    }
}

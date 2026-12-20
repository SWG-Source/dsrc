package script.fishing;

import script.library.fishing;
import script.library.fishing_leaderboard;
import script.library.fishing_records;
import script.library.minigame;
import script.library.utils;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.string_id;

public class pole extends script.base_script
{
    public pole()
    {
    }
    public static final String STF = "som/som_item";
    public static final string_id MNU_TACKLE = new string_id(minigame.STF_FISH, "mnu_open_tackle");
    public static final string_id MNU_BAIT = new string_id(minigame.STF_FISH, "mnu_set_bait");
    public static final string_id MNU_CLEAR_BAIT = new string_id(minigame.STF_FISH, "mnu_clear_bait");
    private static final string_id MNU_START_FISHING = new string_id(minigame.STF_FISH, "mnu_start_fishing");
    private static final string_id MNU_STOP_FISHING = new string_id(minigame.STF_FISH, "mnu_stop_fishing");
    private static final string_id SID_NO_FISH_IN_SPACE = new string_id("space/space_interaction", "no_fish_in_space");
    private static final string_id ELUSIVE_FISH_LEADERBOARD = new string_id(minigame.STF_FISH, "mnu_fishing_record_elusive_fish");
    private static final String STF_FISH = "fishing";
    private static final String DISCARD_OFFER = "fishing.discardOffer";
    private static final int DISCARD_WORN = menu_info_types.SERVER_MENU4;
    private static final int DISCARD_SHREDDED = menu_info_types.SERVER_MENU5;
    private static final int KEEP_STALE = menu_info_types.SERVER_MENU6;
    private static final int DISCARD_STALE = menu_info_types.SERVER_MENU7;
    private static final int[] LEADERBOARD_VIEWS = {
        menu_info_types.SERVER_MENU31, menu_info_types.SERVER_MENU32, menu_info_types.SERVER_MENU33,
        menu_info_types.SERVER_MENU34, menu_info_types.SERVER_MENU35, menu_info_types.SERVER_MENU36,
        menu_info_types.SERVER_MENU37, menu_info_types.SERVER_MENU38, menu_info_types.SERVER_MENU39
    };
    // SERVER_MENU47-50 are reserved for no-trade removal and the Galactic Reserve.
    private static final int MY_GUILD = menu_info_types.SERVER_MENU41;
    private static final int MY_CITY = menu_info_types.SERVER_MENU42;
    private int syntheticDiscardAction(obj_id bait) throws InterruptedException
    {
        if (!minigame.isSyntheticBait(bait) || !hasObjVar(bait, minigame.VAR_FISHING_BAIT_STATUS))
        {
            return 0;
        }
        switch (getIntObjVar(bait, minigame.VAR_FISHING_BAIT_STATUS))
        {
            case minigame.BS_SOGGY:
                return DISCARD_WORN;
            case minigame.BS_MUSH:
                return DISCARD_SHREDDED;
            default:
                return 0;
        }
    }
    public int OnReceivedItem(obj_id self, obj_id srcContainer, obj_id transferer, obj_id item) throws InterruptedException
    {
        sendDirtyObjectMenuNotification(self);
        return SCRIPT_CONTINUE;
    }
    public int OnLostItem(obj_id self, obj_id destContainer, obj_id transferer, obj_id item) throws InterruptedException
    {
        utils.removeScriptVar(self, DISCARD_OFFER);
        sendDirtyObjectMenuNotification(self);
        return SCRIPT_CONTINUE;
    }
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        String planetName = getCurrentSceneName();
        if (planetName.startsWith("mustafar"))
        {
            sendSystemMessage(self, new string_id(STF, "cannot_fish"));
            return SCRIPT_CONTINUE;
        }
        obj_id inv = utils.getInventoryContainer(player);
        if (!isIdValid(inv))
        {
            return SCRIPT_CONTINUE;
        }
        obj_id held = getObjectInSlot(player, "hold_r");
        if (utils.isNestedWithin(self, inv) || (self == held))
        {
            boolean isPoleInUse = minigame.isPoleInUse(self);
            if (!isPoleInUse)
            {
                if (held == self)
                {
                    int start = mi.addRootMenu(menu_info_types.SERVER_MENU2, MNU_START_FISHING);
                    obj_id bait = minigame.getBait(self);
                    int discard = syntheticDiscardAction(bait);
                    if (discard != 0)
                    {
                        utils.setScriptVar(self, DISCARD_OFFER, bait);
                        String label = discard == DISCARD_WORN ? "mnu_discard_worn_synthetic_bait" : "mnu_discard_shredded_synthetic_bait";
                        mi.addSubMenu(start, discard, new string_id(STF_FISH, label));
                    }
                    else if (isIdValid(bait) && !minigame.isSyntheticBait(bait))
                    {
                        boolean keep = hasObjVar(player, minigame.VAR_KEEP_STALE_BAIT);
                        mi.addSubMenu(start, keep ? DISCARD_STALE : KEEP_STALE, new string_id(STF_FISH, keep ? "mnu_discard_stale_bait" : "mnu_keep_stale_bait"));
                    }
                }
            }
            else 
            {
                mi.addRootMenu(menu_info_types.SERVER_MENU3, MNU_STOP_FISHING);
            }
        }
        int records = mi.addRootMenu(menu_info_types.SERVER_MENU20, new string_id(STF_FISH, "mnu_fishing_record"));
        mi.addSubMenu(records, menu_info_types.SERVER_MENU21, new string_id(STF_FISH, "mnu_fishing_record_cluster"));
        mi.addSubMenu(records, menu_info_types.SERVER_MENU22, new string_id(STF_FISH, "mnu_fishing_record_self"));
        mi.addSubMenu(records, menu_info_types.SERVER_MENU23, new string_id(STF_FISH, "mnu_fishing_record_target"));
        mi.addRootMenu(menu_info_types.SERVER_MENU30, ELUSIVE_FISH_LEADERBOARD);
        int leaderboard = mi.addRootMenu(menu_info_types.SERVER_MENU40, new string_id(STF_FISH, "mnu_fishing_leaderboard"));
        for (int i = 0; i < fishing_leaderboard.VIEWS.length; ++i)
        {
            mi.addSubMenu(leaderboard, LEADERBOARD_VIEWS[i], new string_id(STF_FISH, fishing_leaderboard.VIEWS[i][0]));
        }
        if (getGuildId(player) > 0)
        {
            mi.addSubMenu(leaderboard, MY_GUILD, new string_id(STF_FISH, fishing_leaderboard.MY_GUILD));
        }
        if (getCitizenOfCityId(player) > 0)
        {
            mi.addSubMenu(leaderboard, MY_CITY, new string_id(STF_FISH, fishing_leaderboard.MY_CITY));
        }
        return SCRIPT_CONTINUE;
    }
    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        sendDirtyObjectMenuNotification(self);
        if (isSpaceScene())
        {
            sendSystemMessage(player, SID_NO_FISH_IN_SPACE);
            return SCRIPT_CONTINUE;
        }
        obj_id inv = utils.getInventoryContainer(player);
        if (!isIdValid(inv))
        {
            return SCRIPT_CONTINUE;
        }
        obj_id held = getObjectInSlot(player, "hold_r");
        if (utils.isNestedWithin(self, inv) || (self == held))
        {
            if (item == menu_info_types.SERVER_MENU2)
            {
                queueCommand(player, (138370278), null, "", COMMAND_PRIORITY_DEFAULT);
            }
            else if (item == DISCARD_WORN || item == DISCARD_SHREDDED)
            {
                obj_id offered = utils.getObjIdScriptVar(self, DISCARD_OFFER);
                utils.removeScriptVar(self, DISCARD_OFFER);
                if (held == self && !minigame.isPoleInUse(self) && offered == minigame.getBait(self) && item == syntheticDiscardAction(offered))
                {
                    minigame.discardBait(player, offered, getIntObjVar(offered, minigame.VAR_FISHING_BAIT_STATUS));
                }
            }
            else if (item == KEEP_STALE || item == DISCARD_STALE)
            {
                obj_id bait = minigame.getBait(self);
                if (held == self && !minigame.isPoleInUse(self) && isIdValid(bait) && !minigame.isSyntheticBait(bait))
                {
                    if (item == KEEP_STALE)
                    {
                        setObjVar(player, minigame.VAR_KEEP_STALE_BAIT, 1);
                    }
                    else
                    {
                        removeObjVar(player, minigame.VAR_KEEP_STALE_BAIT);
                    }
                }
            }
            else if (item == menu_info_types.SERVER_MENU3)
            {
                minigame.stopFishing(player);
            }
        }
        if (item == menu_info_types.SERVER_MENU21)
        {
            fishing_records.requestGalaxy(player, "");
        }
        else if (item == menu_info_types.SERVER_MENU22)
        {
            fishing_records.showPersonal(player, player);
        }
        else if (item == menu_info_types.SERVER_MENU23)
        {
            obj_id target = getIntendedTarget(player);
            if (!isIdValid(target) || !isPlayer(target))
            {
                target = getLookAtTarget(player);
            }
            fishing_records.showPersonal(player, target);
        }
        for (int i = 0; i < LEADERBOARD_VIEWS.length; ++i)
        {
            if (item == LEADERBOARD_VIEWS[i])
            {
                String[] view = fishing_leaderboard.VIEWS[i];
                fishing_leaderboard.requestView(player, view[0], view[1], utils.stringToInt(view[2]), 0);
            }
        }
        if (item == MY_GUILD && getGuildId(player) > 0)
        {
            fishing_leaderboard.requestView(player, fishing_leaderboard.MY_GUILD, fishing_leaderboard.GUILD, 0, getGuildId(player));
        }
        else if (item == MY_CITY && getCitizenOfCityId(player) > 0)
        {
            fishing_leaderboard.requestView(player, fishing_leaderboard.MY_CITY, fishing_leaderboard.CITY, 0, getCitizenOfCityId(player));
        }
        if(item == menu_info_types.SERVER_MENU30) {
            fishing_records.listen(player);
            script.dictionary request = new script.dictionary();
            request.put("viewer", player);
            messageTo(fishing.getMasterFishingObject(), "handleReadElusiveFish", request, 0, false);
        }
        return SCRIPT_CONTINUE;
    }
    public int OnAboutToReceiveItem(obj_id self, obj_id srcContainer, obj_id transferer, obj_id item) throws InterruptedException
    {
        if (isPlayer(transferer) && getGameObjectType(item) != GOT_misc_fishing_bait)
        {
            sendSystemMessage(self, new string_id(STF_FISH, "bait_only"));
            return SCRIPT_OVERRIDE;
        }
        return SCRIPT_CONTINUE;
    }
    public int OnAboutToLoseItem(obj_id self, obj_id destContainer, obj_id transferer, obj_id item) throws InterruptedException
    {
        if (utils.hasScriptVar(self, minigame.SCRIPTVAR_IN_USE))
        {
            obj_id user = utils.getObjIdScriptVar(self, minigame.SCRIPTVAR_IN_USE);
            if (!isIdValid(user))
            {
                utils.removeScriptVar(self, minigame.SCRIPTVAR_IN_USE);
            }
            else 
            {
                sendSystemMessage(self, new string_id(STF_FISH, "cannot_remove_bait"));
                return SCRIPT_OVERRIDE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int OnGetAttributes(obj_id self, obj_id player, String[] names, String[] attribs) throws InterruptedException
    {
        int idx = utils.getValidAttributeIndex(names);
        if (idx == -1)
        {
            return SCRIPT_CONTINUE;
        }
        if (hasObjVar(self, "useModifier"))
        {
            names[idx] = "useModifier";
            float attrib = getIntObjVar(self, "useModifier");
            attribs[idx] = Float.toString(attrib);
            idx++;
            if (idx >= names.length)
            {
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
}

package script.event.lifeday;

import script.library.badge;
import script.library.holiday;
import script.library.static_item;
import script.library.utils;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.string_id;

public class lifeday_tree extends script.base_script
{
    public lifeday_tree()
    {
    }
    private static final string_id TREE_USE = new string_id("spam", "tree_use");
    private static final string_id NOT_OLD_ENOUGH = new string_id("spam", "not_old_enough");
    private static final string_id GIFT_GRANTED = new string_id("spam", "gift_granted");
    private static final String GIFT_SELF = "item_lifeday_gift_self_01_0";
    private static final String GIFT_OTHER = "item_lifeday_gift_other_01_0";
    private static final int[] YEARS = {2008, 2009, 2010, 2011};
    private static final string_id TREE_BADGE = new string_id("spam", "tree_badge");

    private boolean enabled()
    {
        String flag = getConfigSetting("GameServer", "grantGift");
        return holiday.isLifeDayActive() && !"false".equalsIgnoreCase(flag) && !"0".equals(flag);
    }

    private String receipt(int year)
    {
        // The old random grant only recorded gift.xmas09. Keep it for 2009.
        return year == 2009 ? utils.XMAS_RECEIVED_IX_01 : "gift.xmas" + String.valueOf(year).substring(2);
    }

    private String badgeName(int year)
    {
        return "lifeday_badge_" + String.valueOf(year).substring(2);
    }

    // Storyteller trees also use SERVER_MENU1 and SERVER_MENU2 for prop actions.
    // Keep each selection bound to its year even if the server changes modes.
    private int action(int year, boolean gift)
    {
        return (gift ? menu_info_types.SERVER_MENU3 : menu_info_types.SERVER_MENU7) + year - 2008;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (!enabled())
        {
            return SCRIPT_CONTINUE;
        }
        boolean multiple = "all".equals(holiday.getLifeDayYear());
        int gifts = 0;
        int badges = 0;
        for (int year : YEARS)
        {
            if (!holiday.isLifeDayYear(year))
            {
                continue;
            }
            if (!hasObjVar(player, receipt(year)))
            {
                if (gifts == 0)
                {
                    gifts = mi.addRootMenu(multiple ? menu_info_types.ITEM_USE : action(year, true), TREE_USE);
                }
                if (multiple)
                {
                    mi.addSubMenu(gifts, action(year, true), new string_id(String.valueOf(year)));
                }
            }
            if (!hasCompletedCollectionSlot(player, badgeName(year)))
            {
                if (badges == 0)
                {
                    badges = mi.addRootMenu(multiple ? menu_info_types.SERVER_MENU11 : action(year, false), TREE_BADGE);
                }
                if (multiple)
                {
                    mi.addSubMenu(badges, action(year, false), new string_id(String.valueOf(year)));
                }
            }
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (!enabled() || !isIdValid(player))
        {
            return SCRIPT_CONTINUE;
        }
        for (int year : YEARS)
        {
            if (!holiday.isLifeDayYear(year))
            {
                continue;
            }
            if (item == action(year, true) && !hasObjVar(player, receipt(year)))
            {
                if (year == 2010 ? !holiday.isLifeDayEligible2010(player)
                        : !isGod(player) && getCurrentBirthDate() - getPlayerBirthDate(player) < 5)
                {
                    sendSystemMessage(player, year == 2010 && holiday.isLifeDayTrialAccount(player)
                            ? new string_id("player_structure", "no_free_trial") : NOT_OLD_ENOUGH);
                    return SCRIPT_CONTINUE;
                }
                grantGift(player, year);
            }
            else if (item == action(year, false) && !hasCompletedCollectionSlot(player, badgeName(year)))
            {
                badge.grantBadge(player, badgeName(year));
            }
        }
        return SCRIPT_CONTINUE;
    }

    private void grantGift(obj_id player, int year) throws InterruptedException
    {
        obj_id inv = utils.getInventoryContainer(player);
        if (!isValidId(inv) || !exists(inv) || getVolumeFree(inv) < 2)
        {
            sendSystemMessage(player, new string_id("player_structure", "inventory_full_generic"));
            return;
        }
        // Only the 2008-2011 city event boxes form a consecutive range (03-06).
        int suffix = 3 + year - 2008;
        obj_id personal = static_item.createNewItemFunction(GIFT_SELF + suffix, inv);
        if (!isValidId(personal) || !exists(personal))
        {
            return;
        }
        obj_id friend = static_item.createNewItemFunction(GIFT_OTHER + suffix, inv);
        if (!isValidId(friend) || !exists(friend) || !setObjVar(friend, utils.LIFEDAY_OWNER, player)
                || !setObjVar(player, receipt(year), 1))
        {
            if (isValidId(friend) && exists(friend))
            {
                destroyObject(friend);
            }
            destroyObject(personal);
            return;
        }
        utils.sendMail(utils.GIFT_GRANTED_SUB, utils.GIFT_GRANTED, player, "System");
        sendSystemMessage(player, GIFT_GRANTED);
        CustomerServiceLog("grantGift", player + " received the " + year + " Life Day gift pair.");
    }
}

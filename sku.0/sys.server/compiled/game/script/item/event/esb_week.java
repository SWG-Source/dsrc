package script.item.event;

import script.*;
import script.library.static_item;
import script.library.utils;

public class esb_week extends script.base_script
{
    private static final String PREFIX = "item_publish_gift_esb_week_";
    private static final String[] COSTUMES = {
        "item_esb_lando_costume", "item_esb_han_solo_costume", "item_esb_leia_costume", "item_esb_luke_costume"
    };

    public static void issue(obj_id player, int week) throws InterruptedException
    {
        if (week < 1 || week > COSTUMES.length || hasObjVar(player, "publish_gifts.has_esb_rewards"))
        {
            return;
        }
        int born = getPlayerBirthDate(player);
        String marker = "publish_gifts.esb_week_" + week;
        if (born < 0 || getCurrentBirthDate() - born < 10 || hasObjVar(player, marker))
        {
            return;
        }
        obj_id gift = static_item.createNewItemFunction(PREFIX + week, utils.getInventoryContainer(player));
        if (isIdValid(gift))
        {
            if (!setObjVar(player, marker, 1))
            {
                destroyObject(gift);
                return;
            }
            showLootBox(player, new obj_id[] {gift});
        }
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (!self.isBeingDestroyed() && utils.isNestedWithin(self, utils.getInventoryContainer(player)))
        {
            mi.addRootMenuOrServerNotify(menu_info_types.ITEM_USE, new string_id("spam", "open_crate"));
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int selected) throws InterruptedException
    {
        if (selected != menu_info_types.ITEM_USE || self.isBeingDestroyed() || !utils.isNestedWithin(self, utils.getInventoryContainer(player)))
        {
            return SCRIPT_CONTINUE;
        }
        obj_id inv = utils.getInventoryContainer(player);
        if (getVolumeFree(inv) < 3)
        {
            sendSystemMessage(player, new string_id("spam", "npc_vendor_player_inv_full"));
            return SCRIPT_CONTINUE;
        }
        for (int i = 0; i < COSTUMES.length; ++i)
        {
            int week = i + 1;
            if (!(PREFIX + week).equals(getStaticItemName(self)))
            {
                continue;
            }
            obj_id piece = createObjectInInventoryAllowOverload("object/tangible/collection/esb_week_" + week + ".iff", player);
            if (!isIdValid(piece))
            {
                break;
            }
            obj_id costume = static_item.createNewItemFunction(COSTUMES[i], inv);
            if (!isIdValid(costume))
            {
                destroyObject(piece);
                break;
            }
            // The normal kit supplies one charge. Add five for the six-shroud stack.
            obj_id kit = static_item.createNewItemFunction("item_costume_kit", inv, 5);
            if (!isIdValid(kit))
            {
                destroyObject(costume);
                destroyObject(piece);
                break;
            }
            if (!destroyObject(self))
            {
                destroyObject(kit);
                destroyObject(costume);
                destroyObject(piece);
                break;
            }
            showLootBox(player, new obj_id[] {piece, costume, kit});
            break;
        }
        return SCRIPT_CONTINUE;
    }
}

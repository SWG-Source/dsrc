package script.item.event;

import script.*;
import script.library.static_item;
import script.library.utils;

public class esb_painting extends script.base_script
{
    private static final String CLAIM = "publish_gifts.esb_painting";
    private static final String[] PAINTINGS = {
        "item_esb_xwing_painting", "item_esb_destroyer_painting", "item_esb_firespray_painting"
    };
    private static final int[] CHOICES = {
        menu_info_types.SERVER_MENU1, menu_info_types.SERVER_MENU2, menu_info_types.SERVER_MENU3
    };

    public static void issue(obj_id player) throws InterruptedException
    {
        if (!hasObjVar(player, CLAIM))
        {
            obj_id gift = static_item.createNewItemFunction("item_publish_gift_post_esb_painting", utils.getInventoryContainer(player));
            if (isIdValid(gift))
            {
                if (!setObjVar(player, CLAIM, 1))
                {
                    destroyObject(gift);
                    return;
                }
                showLootBox(player, new obj_id[] {gift});
            }
        }
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (!self.isBeingDestroyed() && utils.isNestedWithin(self, utils.getInventoryContainer(player)))
        {
            for (int i = 0; i < CHOICES.length; ++i)
            {
                mi.addRootMenuOrServerNotify(CHOICES[i], new string_id("static_item_n", PAINTINGS[i]));
            }
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int selected) throws InterruptedException
    {
        if (self.isBeingDestroyed() || !utils.isNestedWithin(self, utils.getInventoryContainer(player)))
        {
            return SCRIPT_CONTINUE;
        }
        for (int i = 0; i < CHOICES.length; ++i)
        {
            if (selected == CHOICES[i])
            {
                obj_id painting = static_item.createNewItemFunction(PAINTINGS[i], utils.getInventoryContainer(player));
                if (isIdValid(painting))
                {
                    if (!destroyObject(self))
                    {
                        destroyObject(painting);
                        break;
                    }
                    showLootBox(player, new obj_id[] {painting});
                }
                break;
            }
        }
        return SCRIPT_CONTINUE;
    }
}

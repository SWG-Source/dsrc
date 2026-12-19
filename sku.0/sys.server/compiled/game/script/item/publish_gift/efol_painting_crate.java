package script.item.publish_gift;

import script.dictionary;
import script.library.holiday;
import script.library.static_item;
import script.library.sui;
import script.library.utils;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.string_id;

public class efol_painting_crate extends script.base_script
{
    private static final String PAGE = "efol.paintingPage";
    private static final String CRATE = "item_publish_gift_post_efol_11_painting";
    private static final String[] PAINTINGS = {
            "item_frn_all_painting_efol_11_s01",
            "item_frn_all_painting_efol_11_s02",
            "item_frn_all_painting_efol_11_s03",
            "item_frn_all_painting_efol_11_s04",
            "item_frn_all_painting_efol_11_s05"
    };

    private boolean canOpen(obj_id self, obj_id player) throws InterruptedException
    {
        // The post-festival gift remains usable after the event ends.
        return holiday.isLoveDaySelected(2011) && !self.isBeingDestroyed()
                && isIdValid(player) && utils.isNestedWithin(self, utils.getInventoryContainer(player));
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        if (canOpen(self, player))
        {
            menu.addRootMenuOrServerNotify(menu_info_types.ITEM_USE, new string_id("ui_radial", "item_use"));
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item == menu_info_types.ITEM_USE && canOpen(self, player))
        {
            String[] choices = new String[PAINTINGS.length];
            for (int i = 0; i < choices.length; ++i)
            {
                choices[i] = "@static_item_n:" + PAINTINGS[i];
            }
            int page = sui.listbox(self, player, "@static_item_d:" + CRATE, sui.OK_CANCEL,
                    "@static_item_n:" + CRATE, choices, "selectPainting", true, false);
            if (page >= 0)
            {
                utils.setScriptVar(self, PAGE, page);
            }
        }
        return SCRIPT_CONTINUE;
    }

    public int selectPainting(obj_id self, dictionary params) throws InterruptedException
    {
        if (params == null || !utils.hasScriptVar(self, PAGE)
                || utils.getIntScriptVar(self, PAGE) != params.getInt("pageId"))
        {
            return SCRIPT_CONTINUE;
        }
        utils.removeScriptVar(self, PAGE);
        obj_id player = sui.getPlayerId(params);
        int choice = sui.getListboxSelectedRow(params);
        if (sui.getIntButtonPressed(params) != sui.BP_OK || choice < 0
                || choice >= PAINTINGS.length || !canOpen(self, player))
        {
            return SCRIPT_CONTINUE;
        }
        obj_id painting = static_item.createNewItemFunction(PAINTINGS[choice], utils.getInventoryContainer(player));
        if (isIdValid(painting) && exists(painting) && !destroyObject(self))
        {
            destroyObject(painting);
        }
        return SCRIPT_CONTINUE;
    }
}

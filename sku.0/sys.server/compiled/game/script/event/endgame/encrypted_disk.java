package script.event.endgame;

import script.library.holiday;
import script.library.static_item;
import script.library.utils;
import script.menu_info;
import script.menu_info_data;
import script.menu_info_types;
import script.obj_id;
import script.string_id;

public class encrypted_disk extends script.base_script
{
    private static final String IMPERIAL = "item_eow_imperial_data_disk_";
    private static final String REBEL = "item_eow_rebel_data_disk_";
    private static final string_id COMBINE = new string_id("eow", "combine_disks");

    private String getSetPrefix(obj_id self)
    {
        String key = getStaticItemName(self);
        if (key == null || key.isEmpty())
        {
            return null;
        }
        int last = key.length() - 1;
        if (key.charAt(last) < '1' || key.charAt(last) > '5')
        {
            return null;
        }
        String prefix = key.substring(0, last);
        return IMPERIAL.equals(prefix) || REBEL.equals(prefix) ? prefix : null;
    }

    private obj_id[] findSet(obj_id self, obj_id player, String prefix) throws InterruptedException
    {
        if (prefix == null || !holiday.isEndgameActive())
        {
            return null;
        }
        obj_id inventory = utils.getInventoryContainer(player);
        String selected = getStaticItemName(self);
        obj_id[] disks = new obj_id[5];
        for (int i = 0; i < disks.length; ++i)
        {
            String key = prefix + (i + 1);
            // Use the selected stack even if the player split another stack of the same number.
            obj_id disk = key.equals(selected) ? self : utils.getStaticItemInInventory(player, key);
            if (!isIdValid(disk) || !utils.isNestedWithin(disk, inventory) || isInSecureTrade(disk))
            {
                return null;
            }
            disks[i] = disk;
        }
        return disks;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        if (findSet(self, player, getSetPrefix(self)) != null)
        {
            int id = menu.addRootMenu(menu_info_types.SERVER_MENU1, COMBINE);
            menu_info_data option = menu.getMenuItemById(id);
            if (option != null)
            {
                option.setServerNotify(true);
            }
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != menu_info_types.SERVER_MENU1)
        {
            return SCRIPT_CONTINUE;
        }
        // The holiday or the player's inventory may have changed since the menu opened.
        String prefix = getSetPrefix(self);
        obj_id[] disks = findSet(self, player, prefix);
        if (disks == null)
        {
            return SCRIPT_CONTINUE;
        }
        obj_id plan = static_item.createNewItemFunction(prefix + "combined", utils.getInventoryContainer(player));
        if (isIdValid(plan))
        {
            for (obj_id disk : disks)
            {
                static_item.decrementStaticItem(disk);
            }
        }
        return SCRIPT_CONTINUE;
    }
}

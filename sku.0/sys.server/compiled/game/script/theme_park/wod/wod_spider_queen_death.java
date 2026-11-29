package script.theme_park.wod;

import script.*;
import script.base_class.*;
import script.combat_engine.*;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Vector;
import script.base_script;

import script.library.create;
import script.library.utils;
import script.library.ai_lib;
import script.library.money;
import script.library.loot;
import script.library.jedi;
import script.library.static_item;

public class wod_spider_queen_death extends script.base_script
{
    public wod_spider_queen_death()
    {
    }
    public static final String NS_BACKPACK_SCHEMATIC = "item_wod_bossloot_ns_backpack";
    public static final String SMC_BACKPACK_SCHEMATIC = "item_wod_bossloot_smc_backpack";
    public int aiCorpsePrepared(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id inv = utils.getInventoryContainer(self);
        int lootChance = rand(1, 100);
        String itemName = null;
        if (lootChance <= 15)
        {
            itemName = NS_BACKPACK_SCHEMATIC;
        }
        if (lootChance > 15 && lootChance <= 30)
        {
            itemName = SMC_BACKPACK_SCHEMATIC;
        }
        if (itemName == null)
        {
            CustomerServiceLog("wod_themepark", "wod_boss_loot: boss=spider_queen bossId=" + self + " roll=" + lootChance + " result=no_special_drop");
            return SCRIPT_CONTINUE;
        }
        obj_id reward = static_item.createNewItemFunction(itemName, inv);
        CustomerServiceLog("wod_themepark", "wod_boss_loot: boss=spider_queen bossId=" + self + " roll=" + lootChance + " item=" + itemName + " created=" + isIdValid(reward) + " rewardId=" + reward);
        return SCRIPT_CONTINUE;
    }
}

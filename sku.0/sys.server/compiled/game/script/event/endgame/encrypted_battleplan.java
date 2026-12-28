package script.event.endgame;

import script.library.holiday;
import script.library.skill;
import script.library.static_item;
import script.library.utils;
import script.menu_info;
import script.menu_info_data;
import script.menu_info_types;
import script.obj_id;
import script.string_id;

public class encrypted_battleplan extends script.base_script
{
    private static final string_id DECODE = new string_id("treasure_map/treasure_map", "decode");
    private static final int SUCCESS_PERCENT = 75;

    private String getDecodedPlan(obj_id self, obj_id player) throws InterruptedException
    {
        if (!holiday.isEndgameActive() || !exists(self) || !isPlayer(player)
            || !"trader".equals(skill.getProfessionName(getSkillTemplate(player)))
            || !utils.isNestedWithin(self, utils.getInventoryContainer(player)) || isInSecureTrade(self))
        {
            return null;
        }
        // Crafted plans can lack a static key. If present, it must agree with the combined disk.
        String template = getTemplateName(self);
        String key = getStaticItemName(self);
        boolean unkeyed = key == null || key.isEmpty();
        if ("object/tangible/content/eow/final_data_disk.iff".equals(template)
            && (unkeyed || "item_eow_imperial_data_disk_combined".equals(key)))
        {
            return "item_eow_imperial_battle_plans";
        }
        if ("object/tangible/content/eow/final_data_disk_rebel.iff".equals(template)
            && (unkeyed || "item_eow_rebel_data_disk_combined".equals(key)))
        {
            return "item_eow_rebel_battle_plans";
        }
        return null;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        if (getDecodedPlan(self, player) != null)
        {
            int id = menu.addRootMenu(menu_info_types.SERVER_MENU1, DECODE);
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
        String result = getDecodedPlan(self, player);
        if (result == null)
        {
            return SCRIPT_CONTINUE;
        }
        obj_id decoded = null;
        if (rand(1, 100) <= SUCCESS_PERCENT)
        {
            decoded = static_item.createNewItemFunction(result, utils.getInventoryContainer(player));
            if (!isIdValid(decoded))
            {
                return SCRIPT_CONTINUE;
            }
        }
        // Either outcome costs one plan. Roll back the award if the input could not be consumed.
        int count = getCount(self);
        boolean consumed = count > 1 ? setCount(self, count - 1) : destroyObject(self);
        if (!consumed && isIdValid(decoded))
        {
            destroyObject(decoded);
        }
        return SCRIPT_CONTINUE;
    }
}

package script.item;

import script.*;
import script.item.loot_schematic.loot_schematic;
import script.library.prose;
import script.library.skill;
import script.library.township;
import script.library.utils;

public class language_manual extends script.base_script
{
    private static final String PREFIX = "item_language_";

    private boolean canRead(obj_id self, obj_id player) throws InterruptedException
    {
        return !hasObjVar(self, township.OBJECT_FOR_SALE_ON_VENDOR)
            && utils.isNestedWithin(self, utils.getInventoryContainer(player));
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (canRead(self, player))
        {
            mi.addRootMenu(menu_info_types.ITEM_USE, loot_schematic.SID_USE_SKILL);
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != menu_info_types.ITEM_USE || !canRead(self, player))
        {
            return SCRIPT_CONTINUE;
        }
        String name = getStaticItemName(self);
        if (name == null || !name.startsWith(PREFIX))
        {
            return SCRIPT_CONTINUE;
        }
        String language = name.substring(PREFIX.length());
        String base = "social_language_" + language;
        boolean needComprehension = !hasSkill(player, base + "_comprehend");
        boolean needSpeech = !language.equals("wookiee") && !hasSkill(player, base + "_speak");
        if (!needComprehension && !needSpeech)
        {
            sendSystemMessage(player, loot_schematic.SID_ALREADY_HAVE_SKILL);
            return SCRIPT_CONTINUE;
        }

        boolean learned = needComprehension && teach(player, base + "_comprehend");
        if (needSpeech && teach(player, base + "_speak"))
        {
            learned = true;
        }
        if (learned)
        {
            destroyObject(self);
        }
        return SCRIPT_CONTINUE;
    }

    private boolean teach(obj_id player, String skillName) throws InterruptedException
    {
        if (!skill.grantSkillToPlayer(player, skillName))
        {
            return false;
        }
        sendSystemMessageProse(player, prose.getPackage(loot_schematic.SID_SKILL_GRANTED, new string_id("skl_n", skillName)));
        return true;
    }
}

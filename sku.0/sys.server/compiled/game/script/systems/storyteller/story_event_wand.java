package script.systems.storyteller;

import script.*;
import script.library.holiday;
import script.library.storyteller;
import script.library.utils;

public class story_event_wand extends script.base_script
{
    private boolean canUse(obj_id self, obj_id player) throws InterruptedException
    {
        return !isDead(player) && !isIncapacitated(player) && !isInSecureTrade(self)
                && utils.isNestedWithin(self, utils.getInventoryContainer(player));
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (canUse(self, player))
        {
            mi.addRootMenuOrServerNotify(menu_info_types.ITEM_USE, new string_id("storyteller", "persist_target"));
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != menu_info_types.ITEM_USE || !canUse(self, player))
        {
            return SCRIPT_CONTINUE;
        }
        boolean empireDay = "item_st_persist_ed_2011".equals(getStaticItemName(self));
        boolean active = empireDay ? holiday.isEmpireDayYear(2011)
                : holiday.isMoonFestivalActive(2010) || holiday.isMoonFestivalActive(2011);
        if (!active)
        {
            sendSystemMessage(player, new string_id("storyteller", "event_only"));
            return SCRIPT_CONTINUE;
        }
        obj_id target = getIntendedTarget(player);
        if (!isIdValid(target))
        {
            target = getLookAtTarget(player);
        }
        if (!isIdValid(target) || target.isBuildoutObject() || !hasScript(target, storyteller.STORYTELLER_PROP_CONTROL_SCRIPT))
        {
            sendSystemMessage(player, new string_id("storyteller", "invalid_target"));
            return SCRIPT_CONTINUE;
        }
        obj_id owner = getObjIdObjVar(target, storyteller.STORYTELLER_OBJECT_OBJVAR);
        if (!isIdValid(owner) || (owner != player && owner != utils.getObjIdScriptVar(player, "storytellerAssistant")))
        {
            sendSystemMessage(player, new string_id("storyteller", "converter_cannot_use"));
            return SCRIPT_CONTINUE;
        }
        if (hasObjVar(target, prop_controller.DECORATION_EVENT))
        {
            sendSystemMessage(player, new string_id("storyteller", "is_already_persisted"));
            return SCRIPT_CONTINUE;
        }
        String event = empireDay ? prop_controller.EMPIRE_DAY : prop_controller.MOON_FESTIVAL;
        if (!setObjVar(target, prop_controller.DECORATION_EVENT, event))
        {
            return SCRIPT_CONTINUE;
        }
        if (!isObjectPersisted(target) && !persistObject(target))
        {
            removeObjVar(target, prop_controller.DECORATION_EVENT);
            return SCRIPT_CONTINUE;
        }
        if (empireDay)
        {
            messageTo(target, "checkEmpireDayDecoration", null, 600, false);
        }
        sendSystemMessage(player, new string_id("storyteller", "prop_made_persistant"));
        return SCRIPT_CONTINUE;
    }
}

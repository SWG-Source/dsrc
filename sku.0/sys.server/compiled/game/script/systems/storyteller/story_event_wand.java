package script.systems.storyteller;

import script.*;
import script.library.holiday;
import script.library.static_item;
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

    public int OnGetAttributes(obj_id self, obj_id player, String[] names, String[] attribs) throws InterruptedException
    {
        // A device granted with a count, such as the 2011 Life Day gift's 10, shows it as Amount.
        int idx = utils.getValidAttributeIndex(names);
        int count = getCount(self);
        if (idx != -1 && count > 0)
        {
            names[idx] = "num_in_stack";
            attribs[idx] = Integer.toString(count);
        }
        return SCRIPT_CONTINUE;
    }

    private String availableTreeSlot(obj_id player) throws InterruptedException
    {
        // In all-years mode use the first available year, retaining each character's other claim.
        String slot = null;
        for (int year : prop_controller.LIFE_DAY_YEARS)
        {
            if (holiday.isLifeDayYear(year))
            {
                slot = prop_controller.LIFE_DAY_TREE_SLOT + year;
                long value = getCollectionSlotValue(player, slot);
                if (value < 0)
                {
                    return null;
                }
                if (value == 0)
                {
                    return slot;
                }
            }
        }
        if (slot != null)
        {
            sendSystemMessage(player, new string_id("storyteller", slot));
        }
        return null;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != menu_info_types.ITEM_USE || !canUse(self, player))
        {
            return SCRIPT_CONTINUE;
        }
        String device = getStaticItemName(self);
        boolean lifeDay = "item_st_persist_lifeday_2010".equals(device);
        boolean empireDay = "item_st_persist_ed_2011".equals(device);
        boolean loveDay = "item_st_persist_efol_2011".equals(device);
        boolean active;
        if (lifeDay)
        {
            active = holiday.isLifeDayYear(2010) || holiday.isLifeDayYear(2011);
        }
        else if (loveDay)
        {
            active = holiday.isLoveDayYear(2011);
        }
        else
        {
            active = empireDay ? holiday.isEmpireDayYear(2011)
                    : holiday.isMoonFestivalActive(2010) || holiday.isMoonFestivalActive(2011);
        }
        if (!active)
        {
            sendSystemMessage(player, new string_id("storyteller", "event_only"));
            return SCRIPT_CONTINUE;
        }
        if (lifeDay && !holiday.isLifeDayEligible2010(player))
        {
            sendSystemMessage(player, new string_id("spam", "not_old_persist"));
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
        if (loveDay)
        {
            event = prop_controller.LOVE_DAY;
        }
        String treeSlot = null;
        if (lifeDay)
        {
            event = prop_controller.LIFE_DAY;
            String template = getTemplateName(target);
            if ("object/tangible/holiday/life_day/storyteller_lifeday_tree.iff".equals(template)
                    || "object/tangible/storyteller/event_props/pr_lifeday_tree.iff".equals(template))
            {
                treeSlot = availableTreeSlot(player);
                if (treeSlot == null)
                {
                    return SCRIPT_CONTINUE;
                }
                // Store the slot as the mark so the tree only outlives its timer in its own year.
                event = treeSlot;
            }
        }
        if (!setObjVar(target, prop_controller.DECORATION_EVENT, event))
        {
            return SCRIPT_CONTINUE;
        }
        if (treeSlot != null && !modifyCollectionSlotValue(player, treeSlot, 1))
        {
            removeObjVar(target, prop_controller.DECORATION_EVENT);
            return SCRIPT_CONTINUE;
        }
        if (!isObjectPersisted(target) && !persistObject(target))
        {
            if (treeSlot != null)
            {
                modifyCollectionSlotValue(player, treeSlot, -1);
            }
            removeObjVar(target, prop_controller.DECORATION_EVENT);
            return SCRIPT_CONTINUE;
        }
        if (empireDay)
        {
            messageTo(target, "checkEmpireDayDecoration", null, 600, false);
        }
        else if (prop_controller.MOON_FESTIVAL.equals(event))
        {
            messageTo(target, "checkMoonFestivalDecoration", null, 600, false);
        }
        else if (loveDay)
        {
            messageTo(target, "checkLoveDayDecoration", null, 600, false);
        }
        sendSystemMessage(player, new string_id("storyteller", "prop_made_persistant"));
        if (loveDay)
        {
            // GU19.6: the Festival of Love device marks 10 props; its count is set from master_item charges.
            static_item.decrementStaticItem(self);
        }
        return SCRIPT_CONTINUE;
    }
}

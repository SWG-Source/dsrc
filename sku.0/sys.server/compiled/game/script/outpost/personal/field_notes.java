package script.outpost.personal;

import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_extension;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;
import script.library.utils;

/** Optional on a real survey tool. The tool never stores or returns a character's field data. */
public final class field_notes extends outpost_systems_menu
{
    private static final int NOTES = menu_info_types.SERVER_MENU37;
    private static final int CHART = menu_info_types.SERVER_MENU38;

    private static Entry available(obj_id tool, obj_id actor, int slot) throws InterruptedException
    {
        String selector = slot == NOTES ? "outpost.personalSurvey" : "outpost.personalChart";
        if (!isIdValid(actor) || !isPlayer(actor) || !isPlayerConnected(actor) || !hasScript(actor, "outpost.personal.records") ||
            !hasScript(tool, "item.survey_tool.survey_tool_script") || !utils.isNestedWithin(tool, actor) ||
            !hasObjVar(tool, selector) || !hasObjVar(actor, selector))
            return null;
        Entry rule = outpost_extension.require(getStringObjVar(tool, selector), slot == NOTES ? "M155" : "M490");
        outpost_extension.authorize(rule, tool);
        if (!rule.id.equals(getStringObjVar(actor, selector))) return null;
        String key = "outpost.extensions." + rule.value("scope");
        return hasObjVar(actor,key + ".entry") && hasObjVar(actor,key + ".pin") &&
            rule.id.equals(getStringObjVar(actor,key + ".entry")) &&
            rule.fingerprint.equals(getStringObjVar(actor,key + ".pin")) ? rule : null;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        for (int slot : new int[]{NOTES,CHART})
        {
            try
            {
                Entry rule = available(self, player, slot);
                if (rule != null) offerMenu(rule,self,player,menu,slot,slot == NOTES ? "Field records" : "Survey chart");
            }
            catch (IllegalArgumentException unavailable) { /* The other rule can be active independently. */ }
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != NOTES && item != CHART) return SCRIPT_CONTINUE;
        try
        {
            Entry rule = available(self, player, item);
            if (rule == null || !chose(rule,self,player,item)) return SCRIPT_CONTINUE;
            dictionary request = new dictionary();
            request.put("tool",self);
            request.put("feature",rule.value("feature"));
            request.put("entry",rule.id);
            request.put("pin",rule.fingerprint);
            if (!messageTo(player,"outpostOpenNotes",request,0.0f,false))
                tell(player,"Field records unavailable. Please try again.");
        }
        catch (IllegalArgumentException unavailable) { tell(player,"This survey tool is no longer enrolled."); }
        return SCRIPT_CONTINUE;
    }
}

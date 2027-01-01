package script.outpost.systems;

import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;
import script.library.outpost_systems_trade;
import script.library.utils;

/** Extra radial on a held survey tool or a specific manufacturing schematic. */
public class tool_actions extends outpost_systems_menu
{
    private static final int MENU = menu_info_types.SERVER_MENU42;
    private static final String SURVEY = "galaxy.resource/1";
    private static final String BATCH = "galaxy.schematic/1";

    private static Entry held(obj_id self, obj_id player) throws InterruptedException
    {
        Entry e = binding(self, "tool", SURVEY, BATCH);
        if (e == null || !utils.isNestedWithin(self, player) || isInSecureTrade(self))
            return null;
        if (SURVEY.equals(e.capability))
            return hasScript(self, "item.survey_tool.survey_tool_script") ? e : null;
        return e.value("schematic").equals(getDraftSchematic(self))
            && e.integer("revision") == getIntObjVar(self, "outpost.systems.recipeRevision") ? e : null;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        Entry e = held(self, player);
        String label = e != null && SURVEY.equals(e.capability) ? "Survey " + e.value("resource") : "Check at targeted station";
        offerMenu(e, self, player, menu, MENU, label);
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != MENU)
            return SCRIPT_CONTINUE;
        Entry e = held(self, player);
        if (!chose(e, self, player, MENU))
            return SCRIPT_CONTINUE;
        if (SURVEY.equals(e.capability))
        {
            if (!outpost_systems_trade.survey(e.id, player, self))
                tell(player, "No matching survey is available here. Check the deposit region, tool class and saved range settings.");
        }
        else
        {
            obj_id station = getTarget(player);
            if (!atConsole(player, station) || !e.value("station").equals(getTemplateName(station)))
                tell(player, "Target the matching crafting station and stand next to it before checking this schematic.");
            else if (outpost_systems_trade.inspectBatch(e.id, player, self, getIntObjVar(self, "outpost.systems.recipeRevision")))
                tell(player, "The recipe and station match. Remaining units " + getSchematicItemCount(self) + ". No materials were spent.");
            else
                tell(player, "This batch could not be verified. Check skills, filled slots, experimental ranges and remaining uses.");
        }
        return SCRIPT_CONTINUE;
    }
}

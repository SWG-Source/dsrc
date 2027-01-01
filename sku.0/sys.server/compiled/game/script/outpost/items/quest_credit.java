package script.outpost.items;

import script.obj_id;
import script.library.outpost_items;
import script.library.outpost_items_menu;

/** Opt in on a character. Only the actual quest event enters this hook. */
public class quest_credit extends script.base_script
{
    public int OnQuestCompleted(obj_id self, int questCrc) throws InterruptedException
    {
        if (hasObjVar(self, "outpost.items.grant"))
        {
            try
            {
                outpost_items.grant(getStringObjVar(self, "outpost.items.grant"), self, questCrc);
            }
            catch (IllegalArgumentException unavailable)
            {
                outpost_items_menu.refusal(self, unavailable);
            }
        }
        if (hasObjVar(self, "outpost.items.benefit"))
        {
            try
            {
                outpost_items.benefit(getStringObjVar(self, "outpost.items.benefit"), self, questCrc);
            }
            catch (IllegalArgumentException unavailable)
            {
                outpost_items_menu.refusal(self, unavailable);
            }
        }
        return SCRIPT_CONTINUE;
    }
}

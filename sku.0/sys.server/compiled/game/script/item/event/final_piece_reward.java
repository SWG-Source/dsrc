package script.item.event;

import script.menu_info;
import script.obj_id;
import script.library.pgc_quests;

// Previewing the reward inside the Chronicle must not allow collecting it.
public class final_piece_reward extends script.systems.collections.consume_loot
{
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        return pgc_quests.isPgcQuestObject(getContainedBy(self))
                ? SCRIPT_CONTINUE : super.OnObjectMenuRequest(self, player, menu);
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int action) throws InterruptedException
    {
        return pgc_quests.isPgcQuestObject(getContainedBy(self))
                ? SCRIPT_CONTINUE : super.OnObjectMenuSelect(self, player, action);
    }
}

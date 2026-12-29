package script.conversation;

import script.library.chat;
import script.library.holiday;
import script.library.utils;
import script.obj_id;
import script.string_id;

public class imperial_eow_vendor extends script.base_script
{
    public int OnStartNpcConversation(obj_id self, obj_id player) throws InterruptedException
    {
        if (!holiday.isEndgameActive() || !isPlayer(player))
        {
            return SCRIPT_CONTINUE;
        }
        int stage = holiday.getEndgameStage();
        if (stage != holiday.ENDGAME_STAGE_SCORE_FREEZE && stage != holiday.ENDGAME_STAGE_RESTART)
        {
            return SCRIPT_CONTINUE;
        }
        // Only the missing-plans reply is known. Leave all plans untouched.
        if (utils.getStaticItemInInventory(player, "item_eow_rebel_battle_plans") == null)
        {
            chat.chat(self, player, new string_id("conversation/imperial_eow_vendor", "s_16"));
        }
        return SCRIPT_CONTINUE;
    }
}

package script.conversation;

import script.library.chat;
import script.library.holiday;
import script.obj_id;
import script.string_id;

public class eow_jabba extends script.base_script
{
    public int OnStartNpcConversation(obj_id self, obj_id player) throws InterruptedException
    {
        if (holiday.isEndgameActive())
        {
            chat.chat(self, player, new string_id("conversation/eow_jabba", "s_3"));
        }
        return SCRIPT_CONTINUE;
    }
}

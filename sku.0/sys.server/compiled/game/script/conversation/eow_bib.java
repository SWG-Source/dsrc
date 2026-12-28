package script.conversation;

import script.event.endgame.party_costume;
import script.library.ai_lib;
import script.library.chat;
import script.obj_id;
import script.string_id;

public class eow_bib extends script.base_script
{
    private static final String CONVERSATION = "eow_bib";
    private static final String TABLE = "conversation/eow_bib";
    private static final string_id COSTUME = new string_id(TABLE, "s_16");
    private static final string_id REMOVE = new string_id("ui", "remove");
    private static final string_id CONFLICT = new string_id(TABLE, "s_14");

    public int OnStartNpcConversation(obj_id self, obj_id player) throws InterruptedException
    {
        if (party_costume.currentParty() < 0 || ai_lib.isInCombat(player))
        {
            return SCRIPT_OVERRIDE;
        }
        if (party_costume.conflict(player))
        {
            chat.chat(self, player, CONFLICT);
            return SCRIPT_CONTINUE;
        }
        string_id[] options = party_costume.wearing(player)
                ? new string_id[] { COSTUME, REMOVE } : new string_id[] { COSTUME };
        npcStartConversation(player, self, CONVERSATION, new string_id(TABLE, "s_4"), options);
        return SCRIPT_CONTINUE;
    }

    public int OnNpcConversationResponse(obj_id self, String conversationId, obj_id player, string_id response) throws InterruptedException
    {
        if (!CONVERSATION.equals(conversationId) || response == null)
        {
            return SCRIPT_CONTINUE;
        }
        if (party_costume.currentParty() < 0 || ai_lib.isInCombat(player))
        {
            npcEndConversation(player);
        }
        else if (party_costume.conflict(player))
        {
            npcEndConversationWithMessage(player, CONFLICT);
        }
        else if (REMOVE.equals(response) && party_costume.wearing(player))
        {
            party_costume.removeCostume(player);
            npcEndConversationWithMessage(player, new string_id(TABLE, "s_22"));
        }
        else if (COSTUME.equals(response) && party_costume.change(player))
        {
            npcEndConversationWithMessage(player, new string_id(TABLE, "s_18"));
        }
        else
        {
            npcEndConversation(player);
        }
        return SCRIPT_CONTINUE;
    }
}

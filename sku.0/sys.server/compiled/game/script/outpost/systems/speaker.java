package script.outpost.systems;

import script.obj_id;
import script.string_id;
import script.library.outpost_release;
import script.library.outpost_systems_story;

/** Opt in on a dedicated conversation NPC with a reviewed entry and opening node. */
public class speaker extends script.base_script
{
    private static final String ENTRY = "outpost.systems.dialogueId";

    private static boolean installed(obj_id host, String id)
    {
        return outpost_release.has(id, "galaxy.dialogue/1")
            && outpost_release.require(id, "galaxy.dialogue/1").fingerprint
                .equals(getStringObjVar(host, "outpost.systems.dialoguePin"));
    }

    public int OnStartNpcConversation(obj_id self, obj_id player) throws InterruptedException
    {
        String id = getStringObjVar(self, ENTRY);
        if (!installed(self, id))
            return SCRIPT_CONTINUE;
        return outpost_systems_story.dialogue(id, self, player) ? SCRIPT_CONTINUE : SCRIPT_OVERRIDE;
    }

    public int OnNpcConversationResponse(obj_id self, String conversation, obj_id player, string_id response)
        throws InterruptedException
    {
        String id = getStringObjVar(self, ENTRY);
        if (installed(self, id) && conversation != null && conversation.startsWith("outpost_"))
            outpost_systems_story.reply(id, self, conversation, player, response);
        return SCRIPT_CONTINUE;
    }

    public int OnEndNpcConversation(obj_id self, obj_id player) throws InterruptedException
    {
        String id = getStringObjVar(self, ENTRY);
        if (installed(self, id))
            outpost_systems_story.forgetDialogue(id, self, player);
        return SCRIPT_CONTINUE;
    }
}

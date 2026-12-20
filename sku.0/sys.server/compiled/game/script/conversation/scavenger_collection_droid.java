package script.conversation;

import script.*;
import script.library.ai_lib;
import script.library.holiday;
import script.library.utils;

// Reprogrammed Scavenger Droid (creature key scavenger_collection_droid): Jabba's end-of-war
// Scavenger Hunt. Uses only the existing conversation/scavenger_droid strings and talks only while
// the owner-controlled endgame holiday is active. Separate from systems.event_perk.scavenger_droid.
public class scavenger_collection_droid extends script.base_script
{
    public scavenger_collection_droid()
    {
    }
    public static final String c_stringFile = "conversation/scavenger_droid";
    public static final String CONVO = "scavenger_collection_droid";
    public static final String BRANCH = "conversation.scavenger_collection_droid.branchId";
    public static final String HUNT_BAG = "eow_scavenger_collection_bag";
    public static final String[] HUNT_SLOTS =
    {
        "eow_scavenger_blackscale",
        "eow_scavenger_huurton",
        "eow_scavenger_meatlump",
        "eow_scavenger_holoshroud",
        "eow_scavenger_hutt_transponder",
        "eow_scavenger_blacksun_scanner"
    };
    public static final int BRANCH_FIRST = 1;
    public static final int BRANCH_EXPLAIN = 2;
    public static final int BRANCH_RETURNING = 3;
    public static final int BRANCH_CLUE = 10;
    // The repeatable clue list: each droid line and the player's reply that asks for the next one.
    public static final String[][] CLUES =
    {
        {"s_60", "s_64"},
        {"s_66", "s_69"},
        {"s_71", "s_73"},
        {"s_75", "s_77"},
        {"s_79", null}
    };
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if ((!isMob(self)) || (isPlayer(self)))
        {
            detachScript(self, "conversation." + CONVO);
        }
        setCondition(self, CONDITION_CONVERSABLE);
        setName(self, new string_id("mob/creature_names", "scavenger_collection_droid"));
        return SCRIPT_CONTINUE;
    }
    public int OnAttach(obj_id self) throws InterruptedException
    {
        setCondition(self, CONDITION_CONVERSABLE);
        setName(self, new string_id("mob/creature_names", "scavenger_collection_droid"));
        return SCRIPT_CONTINUE;
    }
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menuInfo) throws InterruptedException
    {
        int menu = menuInfo.addRootMenu(menu_info_types.CONVERSE_START, null);
        menu_info_data menuInfoData = menuInfo.getMenuItemById(menu);
        menuInfoData.setServerNotify(false);
        setCondition(self, CONDITION_CONVERSABLE);
        return SCRIPT_CONTINUE;
    }
    public int OnIncapacitated(obj_id self, obj_id killer) throws InterruptedException
    {
        clearCondition(self, CONDITION_CONVERSABLE);
        detachScript(self, "conversation." + CONVO);
        return SCRIPT_CONTINUE;
    }
    public boolean isReturningHunter(obj_id player) throws InterruptedException
    {
        for (String slot : HUNT_SLOTS)
        {
            if (hasCompletedCollectionSlot(player, slot))
            {
                return true;
            }
        }
        return utils.playerHasStaticItemInBankOrInventory(player, HUNT_BAG);
    }
    public string_id[] responses(String... ids) throws InterruptedException
    {
        string_id[] result = new string_id[ids.length];
        for (int i = 0; i < ids.length; ++i)
        {
            result[i] = new string_id(c_stringFile, ids[i]);
        }
        return result;
    }
    public void speak(obj_id player, String message, int branch, String... replies) throws InterruptedException
    {
        utils.setScriptVar(player, BRANCH, branch);
        npcSpeak(player, new string_id(c_stringFile, message));
        npcSetConversationResponses(player, responses(replies));
    }
    public void end(obj_id player, String message) throws InterruptedException
    {
        utils.removeScriptVar(player, BRANCH);
        npcEndConversationWithMessage(player, new string_id(c_stringFile, message));
    }
    public void giveClue(obj_id player, int clue) throws InterruptedException
    {
        String[] line = CLUES[clue];
        if (line[1] == null)
        {
            end(player, line[0]);
            return;
        }
        speak(player, line[0], BRANCH_CLUE + clue, line[1]);
    }
    public int OnStartNpcConversation(obj_id self, obj_id player) throws InterruptedException
    {
        obj_id npc = self;
        if (ai_lib.isInCombat(npc) || ai_lib.isInCombat(player) || !holiday.isEndgameActive())
        {
            return SCRIPT_OVERRIDE;
        }
        if (isReturningHunter(player))
        {
            utils.setScriptVar(player, BRANCH, BRANCH_RETURNING);
            prose_package pp = new prose_package();
            pp.stringId = new string_id(c_stringFile, "s_43");
            pp.actor.set(player);
            pp.target.set(npc);
            npcStartConversation(player, npc, CONVO, null, pp, (Object[])responses("s_45", "s_47"));
            return SCRIPT_CONTINUE;
        }
        utils.setScriptVar(player, BRANCH, BRANCH_FIRST);
        npcStartConversation(player, npc, CONVO, new string_id(c_stringFile, "s_40"), responses("s_42"));
        return SCRIPT_CONTINUE;
    }
    public int OnNpcConversationResponse(obj_id self, String conversationId, obj_id player, string_id response) throws InterruptedException
    {
        if (!conversationId.equals(CONVO))
        {
            return SCRIPT_CONTINUE;
        }
        if (!holiday.isEndgameActive())
        {
            utils.removeScriptVar(player, BRANCH);
            npcEndConversation(player);
            return SCRIPT_CONTINUE;
        }
        int branchId = utils.getIntScriptVar(player, BRANCH);
        String id = response.getAsciiId();
        if (branchId == BRANCH_FIRST && id.equals("s_42"))
        {
            speak(player, "s_55", BRANCH_EXPLAIN, "s_57");
            return SCRIPT_CONTINUE;
        }
        if ((branchId == BRANCH_EXPLAIN && id.equals("s_57")) || (branchId == BRANCH_RETURNING && id.equals("s_45")))
        {
            giveClue(player, 0);
            return SCRIPT_CONTINUE;
        }
        if (branchId == BRANCH_RETURNING && id.equals("s_47"))
        {
            end(player, "s_51");
            return SCRIPT_CONTINUE;
        }
        int clue = branchId - BRANCH_CLUE;
        if (clue >= 0 && clue < CLUES.length - 1 && id.equals(CLUES[clue][1]))
        {
            giveClue(player, clue + 1);
            return SCRIPT_CONTINUE;
        }
        utils.removeScriptVar(player, BRANCH);
        npcEndConversation(player);
        return SCRIPT_CONTINUE;
    }
}

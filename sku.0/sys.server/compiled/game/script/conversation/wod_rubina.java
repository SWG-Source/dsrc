package script.conversation;

import script.*;
import script.base_class.*;
import script.combat_engine.*;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Vector;
import script.base_script;

import script.library.ai_lib;
import script.library.badge;
import script.library.chat;
import script.library.conversation;
import script.library.groundquests;
import script.library.utils;

public class wod_rubina extends script.base_script
{
    public wod_rubina()
    {
    }
    public static String c_stringFile = "conversation/wod_rubina";
    public static String FAVOR_OBJVAR = "wod_prologue_quests";
    public static int FAVOR_MIN = -8;
    public static int FAVOR_MAX = 8;
    public void wod_rubina_normalizeFavor(obj_id player) throws InterruptedException
    {
        if (!hasObjVar(player, FAVOR_OBJVAR))
        {
            setObjVar(player, FAVOR_OBJVAR, 0);
            return;
        }
        int favor = getIntObjVar(player, FAVOR_OBJVAR);
        if (favor > FAVOR_MAX)
        {
            setObjVar(player, FAVOR_OBJVAR, FAVOR_MAX);
        }
        else if (favor < FAVOR_MIN)
        {
            setObjVar(player, FAVOR_OBJVAR, FAVOR_MIN);
        }
    }
    public void wod_rubina_adjustFavor(obj_id player, int amount) throws InterruptedException
    {
        wod_rubina_normalizeFavor(player);
        int favor = getIntObjVar(player, FAVOR_OBJVAR) + amount;
        if (favor > FAVOR_MAX)
        {
            favor = FAVOR_MAX;
        }
        else if (favor < FAVOR_MIN)
        {
            favor = FAVOR_MIN;
        }
        setObjVar(player, FAVOR_OBJVAR, favor);
    }
    public void wod_rubina_clearCompletedRepeatableQuests(obj_id player) throws InterruptedException
    {
        String repeatableQuests[] =
        {
            "quest/wod_prologue_kill_rancor",
            "quest/wod_prologue_kill_spider_clan",
            "quest/wod_prologue_herb_gathering",
            "quest/wod_outcast_1",
            "quest/wod_outcast_2",
            "quest/wod_outcast_3",
            "quest/wod_outcast_4",
            "quest/wod_outcast_5",
            "quest/wod_outcast_6",
            "quest/wod_outcast_7"
        };
        for (String questName : repeatableQuests)
        {
            if (questIsQuestComplete(questGetQuestId(questName), player))
            {
                groundquests.clearQuest(player, questName);
            }
        }
    }
    public boolean wod_rubina_condition__defaultCondition(obj_id player, obj_id npc) throws InterruptedException
    {
        return true;
    }
    public boolean wod_rubina_condition_onReturnWalkabout2(obj_id player, obj_id npc) throws InterruptedException
    {
        return groundquests.isTaskActive(player, "wod_prologue_walkabout_02", "speakWithRubina");
    }
    public boolean wod_rubina_condition_walkabout2Finished(obj_id player, obj_id npc) throws InterruptedException
    {
        return questIsQuestComplete(questGetQuestId("quest/wod_prologue_walkabout_02"), player);
    }
    public boolean wod_rubina_condition_oneQuestComplete(obj_id player, obj_id npc) throws InterruptedException
    {
        int status = getIntObjVar(player, "wod_prologue_quests");
        if (status == 1 || status == -1)
        {
            return true;
        }
        return false;
    }
    public boolean wod_rubina_condition_SMSlight(obj_id player, obj_id npc) throws InterruptedException
    {
        int status = getIntObjVar(player, "wod_prologue_quests");
        if (status < -1)
        {
            return true;
        }
        return false;
    }
    public boolean wod_rubina_condition_NSSlight(obj_id player, obj_id npc) throws InterruptedException
    {
        int status = getIntObjVar(player, "wod_prologue_quests");
        if (status > 1)
        {
            return true;
        }
        return false;
    }
    public boolean wod_rubina_condition_SMMost(obj_id player, obj_id npc) throws InterruptedException
    {
        int status = getIntObjVar(player, "wod_prologue_quests");
        if (status < -4)
        {
            return true;
        }
        return false;
    }
    public boolean wod_rubina_condition_NSMost(obj_id player, obj_id npc) throws InterruptedException
    {
        int status = getIntObjVar(player, "wod_prologue_quests");
        if (status > 4)
        {
            return true;
        }
        return false;
    }
    public boolean wod_rubina_condition_SMFull(obj_id player, obj_id npc) throws InterruptedException
    {
        int status = getIntObjVar(player, "wod_prologue_quests");
        if (status < -7)
        {
            return true;
        }
        return false;
    }
    public boolean wod_rubina_condition_NSFull(obj_id player, obj_id npc) throws InterruptedException
    {
        int status = getIntObjVar(player, "wod_prologue_quests");
        if (status > 7)
        {
            return true;
        }
        return false;
    }
    public boolean wod_rubina_condition_onReturnHerbsNS(obj_id player, obj_id npc) throws InterruptedException
    {
        return groundquests.isTaskActive(player, "wod_prologue_herb_gathering", "returnForTreatNightsister");
    }
    public boolean wod_rubina_condition_onReturnRancorNS(obj_id player, obj_id npc) throws InterruptedException
    {
        return groundquests.isTaskActive(player, "wod_prologue_kill_rancor", "waitForRubinaNightsisterRancor") || groundquests.isTaskActive(player, "wod_prologue_kill_spider_clan", "waitForRubinaNightsisterSpider");
    }
    public boolean wod_rubina_condition_zeroQuestComplete(obj_id player, obj_id npc) throws InterruptedException
    {
        int status = getIntObjVar(player, "wod_prologue_quests");
        if (status == 0)
        {
            return true;
        }
        return false;
    }
    public boolean wod_rubina_condition_onReturnWisdomSM(obj_id player, obj_id npc) throws InterruptedException
    {
        return groundquests.isTaskActive(player, "wod_outcast_1", "talkRubinaSinging") || groundquests.isTaskActive(player, "wod_outcast_2", "talkRubinaSinging") || groundquests.isTaskActive(player, "wod_outcast_3", "talkRubinaSinging") || groundquests.isTaskActive(player, "wod_outcast_4", "talkRubinaSinging") || groundquests.isTaskActive(player, "wod_outcast_5", "talkRubinaSinging") || groundquests.isTaskActive(player, "wod_outcast_6", "talkRubinaSinging") || groundquests.isTaskActive(player, "wod_outcast_7", "talkRubinaSinging");
    }
    public boolean wod_rubina_condition_onReturnHerbsSM(obj_id player, obj_id npc) throws InterruptedException
    {
        return groundquests.isTaskActive(player, "wod_prologue_herb_gathering", "returnForTreatSinging");
    }
    public boolean wod_rubina_condition_onReturnWisdomNS(obj_id player, obj_id npc) throws InterruptedException
    {
        return groundquests.isTaskActive(player, "wod_outcast_1", "talkRubinaNightsister") || groundquests.isTaskActive(player, "wod_outcast_2", "talkRubinaNightsister") || groundquests.isTaskActive(player, "wod_outcast_3", "talkRubinaNightsister") || groundquests.isTaskActive(player, "wod_outcast_4", "talkRubinaNightsister") || groundquests.isTaskActive(player, "wod_outcast_5", "talkRubinaNightsister") || groundquests.isTaskActive(player, "wod_outcast_6", "talkRubinaNightsister") || groundquests.isTaskActive(player, "wod_outcast_7", "talkRubinaNightsister");
    }
    public boolean wod_rubina_condition_onReturnRancorSM(obj_id player, obj_id npc) throws InterruptedException
    {
        return groundquests.isTaskActive(player, "wod_prologue_kill_rancor", "waitForRubinaSingingRancor") || groundquests.isTaskActive(player, "wod_prologue_kill_spider_clan", "waitForRubinaSingingSpider");
    }
    public boolean wod_rubina_condition_hasQuestsActive(obj_id player, obj_id npc) throws InterruptedException
    {
        return questIsQuestActive(questGetQuestId("quest/wod_prologue_kill_rancor"), player) || questIsQuestActive(questGetQuestId("quest/wod_prologue_kill_spider_clan"), player) || questIsQuestActive(questGetQuestId("quest/wod_prologue_herb_gathering"), player) || questIsQuestActive(questGetQuestId("quest/wod_outcast_1"), player) || questIsQuestActive(questGetQuestId("quest/wod_outcast_2"), player) || questIsQuestActive(questGetQuestId("quest/wod_outcast_3"), player) || questIsQuestActive(questGetQuestId("quest/wod_outcast_4"), player) || questIsQuestActive(questGetQuestId("quest/wod_outcast_5"), player) || questIsQuestActive(questGetQuestId("quest/wod_outcast_6"), player) || questIsQuestActive(questGetQuestId("quest/wod_outcast_7"), player);
    }
    public boolean wod_rubina_condition_readyToGoNS(obj_id player, obj_id npc) throws InterruptedException
    {
        int status = getIntObjVar(player, "wod_prologue_quests");
        if ((status > 7) && (!groundquests.hasCompletedQuest(player, "wod_rubina_goto_ns")) && (!questIsQuestActive(questGetQuestId("quest/wod_rubina_goto_ns"), player)))
        {
            return true;
        }
        return false;
    }
    public boolean wod_rubina_condition_readyToGoSM(obj_id player, obj_id npc) throws InterruptedException
    {
        int status = getIntObjVar(player, "wod_prologue_quests");
        if ((status < -7) && (!groundquests.hasCompletedQuest(player, "wod_rubina_goto_sm")) && (!questIsQuestActive(questGetQuestId("quest/wod_rubina_goto_sm"), player)))
        {
            return true;
        }
        return false;
    }
    public boolean wod_rubina_condition_onReturnChest(obj_id player, obj_id npc) throws InterruptedException
    {
        if (groundquests.isTaskActive(player, "wod_rubina_chest", "giveCylinder"))
        {
            return true;
        }
        else if (groundquests.hasCompletedQuest(player, "wod_rubina_chest") && !groundquests.hasCompletedQuest(player, "wod_left_behind") && !questIsQuestActive(questGetQuestId("quest/wod_left_behind"), player))
        {
            return true;
        }
        return false;
    }
    public boolean wod_rubina_condition_onReturnLeftBehind(obj_id player, obj_id npc) throws InterruptedException
    {
        return groundquests.isTaskActive(player, "wod_left_behind", "giveCache");
    }
    public void wod_rubina_action_sendReturnedSignalWalkabout2(obj_id player, obj_id npc) throws InterruptedException
    {
        groundquests.sendSignal(player, "speakWithRubina");
    }
    public void wod_rubina_action_grantPrologueHerbs(obj_id player, obj_id npc) throws InterruptedException
    {
        groundquests.grantQuest(player, "quest/wod_prologue_herb_gathering");
    }
    public void wod_rubina_action_grantPrologueEnemies(obj_id player, obj_id npc) throws InterruptedException
    {
        int rng = rand(0, 100);
        if (rng > 50)
        {
            groundquests.grantQuest(player, "quest/wod_prologue_kill_rancor");
        }
        else 
        {
            groundquests.grantQuest(player, "quest/wod_prologue_kill_spider_clan");
        }
    }
    public void wod_rubina_action_grantPrologueWisdom(obj_id player, obj_id npc) throws InterruptedException
    {
        groundquests.grantQuest(player, "quest/wod_outcast_" + rand(1, 7));
    }
    public void wod_rubina_action_sendReturnedRancorNS(obj_id player, obj_id npc) throws InterruptedException
    {
        if (groundquests.isTaskActive(player, "wod_prologue_kill_rancor", "waitForRubinaNightsisterRancor"))
        {
            groundquests.sendSignal(player, "waitForRubinaNightsisterRancor");
            wod_rubina_adjustFavor(player, 1);
            modifyCollectionSlotValue(player, "wod_prologue_kill_rancors_01", 1);
        }
        else if (groundquests.isTaskActive(player, "wod_prologue_kill_spider_clan", "waitForRubinaNightsisterSpider"))
        {
            groundquests.sendSignal(player, "waitForRubinaNightsisterSpider");
            wod_rubina_adjustFavor(player, 1);
            modifyCollectionSlotValue(player, "wod_prologue_kill_spiders_01", 1);
        }
    }
    public void wod_rubina_action_sendReturnedRancorSM(obj_id player, obj_id npc) throws InterruptedException
    {
        if (groundquests.isTaskActive(player, "wod_prologue_kill_rancor", "waitForRubinaSingingRancor"))
        {
            groundquests.sendSignal(player, "waitForRubinaSingingRancor");
            wod_rubina_adjustFavor(player, -1);
            modifyCollectionSlotValue(player, "wod_prologue_kill_rancors_01", 1);
        }
        else if (groundquests.isTaskActive(player, "wod_prologue_kill_spider_clan", "waitForRubinaSingingSpider"))
        {
            groundquests.sendSignal(player, "waitForRubinaSingingSpider");
            wod_rubina_adjustFavor(player, -1);
            modifyCollectionSlotValue(player, "wod_prologue_kill_spiders_01", 1);
        }
    }
    public void wod_rubina_action_sendReturnedHerbsNS(obj_id player, obj_id npc) throws InterruptedException
    {
        if (groundquests.isTaskActive(player, "wod_prologue_herb_gathering", "returnForTreatNightsister"))
        {
            groundquests.sendSignal(player, "selectBasketNightsister");
            wod_rubina_adjustFavor(player, 1);
            modifyCollectionSlotValue(player, "wod_prologue_ns_herb_01", 1);
        }
    }
    public void wod_rubina_action_sendReturnedHerbsSM(obj_id player, obj_id npc) throws InterruptedException
    {
        if (groundquests.isTaskActive(player, "wod_prologue_herb_gathering", "returnForTreatSinging"))
        {
            groundquests.sendSignal(player, "selectBasketSiging");
            wod_rubina_adjustFavor(player, -1);
            modifyCollectionSlotValue(player, "wod_prologue_herb_01", 1);
        }
    }
    public void wod_rubina_action_sendReturnedWisdomNS(obj_id player, obj_id npc) throws InterruptedException
    {
        if (wod_rubina_condition_onReturnWisdomNS(player, npc))
        {
            groundquests.sendSignal(player, "wod_outcast_nightsister_win_2");
            wod_rubina_adjustFavor(player, 1);
            modifyCollectionSlotValue(player, "wod_prologue_nightsister_outcasts_01", 1);
        }
    }
    public void wod_rubina_action_sendReturnedWisdomSM(obj_id player, obj_id npc) throws InterruptedException
    {
        if (wod_rubina_condition_onReturnWisdomSM(player, npc))
        {
            groundquests.sendSignal(player, "wod_outcast_singing_win_2");
            wod_rubina_adjustFavor(player, -1);
            modifyCollectionSlotValue(player, "wod_prologue_singing_outcasts_01", 1);
        }
    }
    public void wod_rubina_action_grantGoToNS(obj_id player, obj_id npc) throws InterruptedException
    {
        groundquests.grantQuest(player, "quest/wod_rubina_goto_ns");
    }
    public void wod_rubina_action_grantGoToSM(obj_id player, obj_id npc) throws InterruptedException
    {
        groundquests.grantQuest(player, "quest/wod_rubina_goto_sm");
    }
    public void wod_rubina_action_sendReturnedSignalChest(obj_id player, obj_id npc) throws InterruptedException
    {
        groundquests.sendSignal(player, "hasGivenCylinder");
    }
    public void wod_rubina_action_grantLeftBehind(obj_id player, obj_id npc) throws InterruptedException
    {
        groundquests.grantQuest(player, "quest/wod_left_behind");
    }
    public void wod_rubina_action_sendReturnedSignalLeftBehind(obj_id player, obj_id npc) throws InterruptedException
    {
        groundquests.sendSignal(player, "gaveCache");
    }
    public float wod_rubina_tokenDF_tokenDF0001(obj_id player, obj_id npc) throws InterruptedException
    {
        return 0.f;
    }
    public int wod_rubina_handleBranch1(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_intro_ask_purpose"))
        {
            wod_rubina_action_sendReturnedSignalWalkabout2(player, npc);
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_intro_return_when_ready");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch3(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_turnin_herbs_choose_nightsister"))
        {
            wod_rubina_action_sendReturnedHerbsNS(player, npc);
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_turnin_herbs_complete_nightsister");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch5(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_turnin_herbs_choose_singing_mountain"))
        {
            wod_rubina_action_sendReturnedHerbsSM(player, npc);
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_turnin_herbs_complete_singing_mountain");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch7(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_turnin_enemies_choose_nightsister"))
        {
            wod_rubina_action_sendReturnedRancorNS(player, npc);
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_turnin_enemies_complete_nightsister");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch9(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_turnin_enemies_choose_singing_mountain"))
        {
            wod_rubina_action_sendReturnedRancorSM(player, npc);
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_turnin_enemies_complete_singing_mountain");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch11(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_turnin_wisdom_choose_nightsister"))
        {
            wod_rubina_action_sendReturnedWisdomNS(player, npc);
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_turnin_wisdom_complete_nightsister");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch13(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_turnin_wisdom_choose_singing_mountain"))
        {
            wod_rubina_action_sendReturnedWisdomSM(player, npc);
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_turnin_wisdom_complete_singing_mountain");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch15(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_chest_present_cylinder"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_chest_request_cylinder");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_chest_handover_cylinder");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 16);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch16(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_chest_handover_cylinder"))
        {
            wod_rubina_action_sendReturnedSignalChest(player, npc);
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_chest_decode_cylinder");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_chest_mention_cylinders");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 17);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch17(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_chest_mention_cylinders"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                wod_rubina_action_grantLeftBehind(player, npc);
                string_id message = new string_id(c_stringFile, "npc_chest_request_cache");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch19(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_cache_report_guardians"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_cache_answer_guardians");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_cache_invite_inspection");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 20);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch20(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_cache_invite_inspection"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_cache_explain_damage");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_cache_call_it_hobby");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 21);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch21(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_cache_call_it_hobby"))
        {
            wod_rubina_action_sendReturnedSignalLeftBehind(player, npc);
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_cache_complete_thanks");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch24(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_task_request"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_task_options_overview");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                boolean hasResponse2 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse2 = true;
                }
                boolean hasResponse3 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse3 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_ask_options");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_accept_herbs_from_menu");
                    }
                    if (hasResponse2)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_accept_enemies_from_menu");
                    }
                    if (hasResponse3)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_accept_wisdom_from_menu");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 25);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_info_request"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_info_ask_topic");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                boolean hasResponse2 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse2 = true;
                }
                boolean hasResponse3 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse3 = true;
                }
                boolean hasResponse4 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse4 = true;
                }
                boolean hasResponse5 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse5 = true;
                }
                boolean hasResponse6 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse6 = true;
                }
                boolean hasResponse7 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse7 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_info_ask_why_favor");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_info_ask_infiltration");
                    }
                    if (hasResponse2)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_lore_ask_witches");
                    }
                    if (hasResponse3)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_lore_ask_singing_mountain");
                    }
                    if (hasResponse4)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_lore_ask_nightsisters");
                    }
                    if (hasResponse5)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_lore_ask_spider_clan");
                    }
                    if (hasResponse6)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_lore_ask_magic");
                    }
                    if (hasResponse7)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_info_ask_task_reminder");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 36);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_status_ask"))
        {
            if (wod_rubina_condition_readyToGoNS(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_ready_nightsister");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_status_travel_nightsister");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_status_defer_nightsister");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 47);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_readyToGoSM(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_ready_singing_mountain");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_status_travel_singing_mountain");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_status_defer_singing_mountain");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 50);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_SMFull(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_full_singing_mountain");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_NSFull(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_full_nightsister");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_SMMost(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_most_singing_mountain");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_NSMost(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_most_nightsister");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_SMSlight(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_slight_singing_mountain");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_NSSlight(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_slight_nightsister");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_oneQuestComplete(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_one_task_complete");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_zeroQuestComplete(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_balanced");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch25(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_task_ask_options"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_task_ask_topic");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                boolean hasResponse2 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse2 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_topic_herbs");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_topic_enemies");
                    }
                    if (hasResponse2)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_topic_wisdom");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 26);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_task_accept_herbs_from_menu"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                wod_rubina_action_grantPrologueHerbs(player, npc);
                string_id message = new string_id(c_stringFile, "npc_task_herbs_turnin_instructions");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_task_accept_enemies_from_menu"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                wod_rubina_action_grantPrologueEnemies(player, npc);
                string_id message = new string_id(c_stringFile, "npc_task_enemies_turnin_instructions");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_task_accept_wisdom_from_menu"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                wod_rubina_action_grantPrologueWisdom(player, npc);
                string_id message = new string_id(c_stringFile, "npc_task_wisdom_instructions");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch26(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_task_topic_herbs"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_task_herbs_explanation");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_herbs_ask_locations");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 27);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_task_topic_enemies"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_task_enemies_explanation");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_enemies_ask_turnin");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 30);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_task_topic_wisdom"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_task_wisdom_explanation");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_wisdom_ask_purpose");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 33);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch27(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_task_herbs_ask_locations"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_task_herbs_locations");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_accept_herbs_from_details");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 28);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch28(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_task_accept_herbs_from_details"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                wod_rubina_action_grantPrologueHerbs(player, npc);
                string_id message = new string_id(c_stringFile, "npc_task_herbs_turnin_instructions");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch30(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_task_enemies_ask_turnin"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_task_enemies_trophy_instructions");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_accept_enemies_from_details");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 31);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch31(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_task_accept_enemies_from_details"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                wod_rubina_action_grantPrologueEnemies(player, npc);
                string_id message = new string_id(c_stringFile, "npc_task_enemies_turnin_instructions");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch33(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_task_wisdom_ask_purpose"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_task_wisdom_outcast_explanation");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_accept_wisdom_from_details");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 34);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch34(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_task_accept_wisdom_from_details"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                wod_rubina_action_grantPrologueWisdom(player, npc);
                string_id message = new string_id(c_stringFile, "npc_task_wisdom_instructions");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch36(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_info_ask_why_favor"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_info_explain_favor");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_info_ask_clan_opposition");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 37);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_info_ask_infiltration"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_info_explain_infiltration");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_lore_ask_witches"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_lore_explain_witches");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_lore_ask_singing_mountain"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_lore_explain_singing_mountain");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_lore_ask_nightsisters"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_lore_explain_nightsisters");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_lore_ask_spider_clan"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_lore_explain_spider_clan");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_lore_ask_magic"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_lore_explain_magic");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_info_ask_task_reminder"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_info_task_reminder");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch37(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_info_ask_clan_opposition"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_info_explain_clan_opposition");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_info_ask_switch_clans");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 38);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch38(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_info_ask_switch_clans"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_info_explain_switch_clans");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch47(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_status_travel_nightsister"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                wod_rubina_action_grantGoToNS(player, npc);
                string_id message = new string_id(c_stringFile, "npc_status_destination_nightsister");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_status_defer_nightsister"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_accept_travel_nightsister");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                boolean hasResponse2 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse2 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_request");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_info_request");
                    }
                    if (hasResponse2)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_status_ask");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 24);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch49(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_task_request"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_task_options_overview");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                boolean hasResponse2 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse2 = true;
                }
                boolean hasResponse3 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse3 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_ask_options");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_accept_herbs_from_menu");
                    }
                    if (hasResponse2)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_accept_enemies_from_menu");
                    }
                    if (hasResponse3)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_accept_wisdom_from_menu");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 25);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_info_request"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_info_ask_topic");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                boolean hasResponse2 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse2 = true;
                }
                boolean hasResponse3 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse3 = true;
                }
                boolean hasResponse4 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse4 = true;
                }
                boolean hasResponse5 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse5 = true;
                }
                boolean hasResponse6 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse6 = true;
                }
                boolean hasResponse7 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse7 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_info_ask_why_favor");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_info_ask_infiltration");
                    }
                    if (hasResponse2)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_lore_ask_witches");
                    }
                    if (hasResponse3)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_lore_ask_singing_mountain");
                    }
                    if (hasResponse4)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_lore_ask_nightsisters");
                    }
                    if (hasResponse5)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_lore_ask_spider_clan");
                    }
                    if (hasResponse6)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_lore_ask_magic");
                    }
                    if (hasResponse7)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_info_ask_task_reminder");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 36);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_status_ask"))
        {
            if (wod_rubina_condition_readyToGoNS(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_ready_nightsister");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_status_travel_nightsister");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_status_defer_nightsister");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 47);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_readyToGoSM(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_ready_singing_mountain");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_status_travel_singing_mountain");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_status_defer_singing_mountain");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 50);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_SMFull(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_full_singing_mountain");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_NSFull(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_full_nightsister");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_SMMost(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_most_singing_mountain");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_NSMost(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_most_nightsister");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_SMSlight(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_slight_singing_mountain");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_NSSlight(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_slight_nightsister");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_oneQuestComplete(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_one_task_complete");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_zeroQuestComplete(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_balanced");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch50(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_status_travel_singing_mountain"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                wod_rubina_action_grantGoToSM(player, npc);
                string_id message = new string_id(c_stringFile, "npc_status_destination_singing_mountain");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_status_defer_singing_mountain"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_accept_travel_singing_mountain");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                boolean hasResponse2 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse2 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_request");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_info_request");
                    }
                    if (hasResponse2)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_status_ask");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 24);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int wod_rubina_handleBranch52(obj_id player, obj_id npc, string_id response) throws InterruptedException
    {
        if (response.equals("player_task_request"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_task_options_overview");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                boolean hasResponse2 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse2 = true;
                }
                boolean hasResponse3 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse3 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_ask_options");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_accept_herbs_from_menu");
                    }
                    if (hasResponse2)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_accept_enemies_from_menu");
                    }
                    if (hasResponse3)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_task_accept_wisdom_from_menu");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 25);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_info_request"))
        {
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_info_ask_topic");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                boolean hasResponse2 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse2 = true;
                }
                boolean hasResponse3 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse3 = true;
                }
                boolean hasResponse4 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse4 = true;
                }
                boolean hasResponse5 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse5 = true;
                }
                boolean hasResponse6 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse6 = true;
                }
                boolean hasResponse7 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse7 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_info_ask_why_favor");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_info_ask_infiltration");
                    }
                    if (hasResponse2)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_lore_ask_witches");
                    }
                    if (hasResponse3)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_lore_ask_singing_mountain");
                    }
                    if (hasResponse4)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_lore_ask_nightsisters");
                    }
                    if (hasResponse5)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_lore_ask_spider_clan");
                    }
                    if (hasResponse6)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_lore_ask_magic");
                    }
                    if (hasResponse7)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_info_ask_task_reminder");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 36);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
        }
        if (response.equals("player_status_ask"))
        {
            if (wod_rubina_condition_readyToGoNS(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_ready_nightsister");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_status_travel_nightsister");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_status_defer_nightsister");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 47);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_readyToGoSM(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_ready_singing_mountain");
                int numberOfResponses = 0;
                boolean hasResponse = false;
                boolean hasResponse0 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse0 = true;
                }
                boolean hasResponse1 = false;
                if (wod_rubina_condition__defaultCondition(player, npc))
                {
                    ++numberOfResponses;
                    hasResponse = true;
                    hasResponse1 = true;
                }
                if (hasResponse)
                {
                    int responseIndex = 0;
                    string_id responses[] = new string_id[numberOfResponses];
                    if (hasResponse0)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_status_travel_singing_mountain");
                    }
                    if (hasResponse1)
                    {
                        responses[responseIndex++] = new string_id(c_stringFile, "player_status_defer_singing_mountain");
                    }
                    utils.setScriptVar(player, "conversation.wod_rubina.branchId", 50);
                    npcSpeak(player, message);
                    npcSetConversationResponses(player, responses);
                }
                else 
                {
                    utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                    npcEndConversationWithMessage(player, message);
                }
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_SMFull(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_full_singing_mountain");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_NSFull(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_full_nightsister");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_SMMost(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_most_singing_mountain");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_NSMost(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_most_nightsister");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_SMSlight(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_slight_singing_mountain");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_NSSlight(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_slight_nightsister");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_oneQuestComplete(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_one_task_complete");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
            if (wod_rubina_condition_zeroQuestComplete(player, npc))
            {
                string_id message = new string_id(c_stringFile, "npc_status_balanced");
                utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
                npcEndConversationWithMessage(player, message);
                return SCRIPT_CONTINUE;
            }
        }
        return SCRIPT_CONTINUE;
    }
    public int OnInitialize(obj_id self) throws InterruptedException
    {
        if ((!isTangible(self)) || (isPlayer(self)))
        {
            detachScript(self, "conversation.wod_rubina");
        }
        setCondition(self, CONDITION_CONVERSABLE);
		setCondition(self, CONDITION_INTERESTING);
        return SCRIPT_CONTINUE;
    }
    public int OnAttach(obj_id self) throws InterruptedException
    {
        setCondition(self, CONDITION_CONVERSABLE);
		setCondition(self, CONDITION_INTERESTING);
        return SCRIPT_CONTINUE;
    }
    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menuInfo) throws InterruptedException
    {
        int menu = menuInfo.addRootMenu(menu_info_types.CONVERSE_START, null);
        menu_info_data menuInfoData = menuInfo.getMenuItemById(menu);
        menuInfoData.setServerNotify(false);
        setCondition(self, CONDITION_CONVERSABLE);
		setCondition(self, CONDITION_INTERESTING);
        return SCRIPT_CONTINUE;
    }
    public int OnIncapacitated(obj_id self, obj_id killer) throws InterruptedException
    {
        clearCondition(self, CONDITION_CONVERSABLE);
		setCondition(self, CONDITION_INTERESTING);
        detachScript(self, "conversation.wod_rubina");
        return SCRIPT_CONTINUE;
    }
    public boolean npcStartConversation(obj_id player, obj_id npc, String convoName, string_id greetingId, prose_package greetingProse, string_id[] responses) throws InterruptedException
    {
        Object[] objects = new Object[responses.length];
        System.arraycopy(responses, 0, objects, 0, responses.length);
        return npcStartConversation(player, npc, convoName, greetingId, greetingProse, objects);
    }
    public int OnStartNpcConversation(obj_id self, obj_id player) throws InterruptedException
    {
        obj_id npc = self;
        if (ai_lib.isInCombat(npc) || ai_lib.isInCombat(player))
        {
            return SCRIPT_OVERRIDE;
        }
        wod_rubina_normalizeFavor(player);
        if (wod_rubina_condition_NSFull(player, npc))
        {
            badge.grantBadge(player, "bdg_wod_ns_trust");
        }
        else if (wod_rubina_condition_SMFull(player, npc))
        {
            badge.grantBadge(player, "bdg_wod_sm_trust");
        }
        if (wod_rubina_condition_onReturnWalkabout2(player, npc))
        {
            string_id message = new string_id(c_stringFile, "npc_intro_greeting");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "player_intro_ask_purpose");
                }
                utils.setScriptVar(player, "conversation.wod_rubina.branchId", 1);
                npcStartConversation(player, npc, "wod_rubina", message, responses);
            }
            else 
            {
                chat.chat(npc, player, message);
            }
            return SCRIPT_CONTINUE;
        }
        if (wod_rubina_condition_onReturnHerbsNS(player, npc))
        {
            string_id message = new string_id(c_stringFile, "npc_turnin_herbs_confirm_nightsister");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "player_turnin_herbs_choose_nightsister");
                }
                utils.setScriptVar(player, "conversation.wod_rubina.branchId", 3);
                npcStartConversation(player, npc, "wod_rubina", message, responses);
            }
            else 
            {
                chat.chat(npc, player, message);
            }
            return SCRIPT_CONTINUE;
        }
        if (wod_rubina_condition_onReturnHerbsSM(player, npc))
        {
            string_id message = new string_id(c_stringFile, "npc_turnin_herbs_confirm_singing_mountain");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "player_turnin_herbs_choose_singing_mountain");
                }
                utils.setScriptVar(player, "conversation.wod_rubina.branchId", 5);
                npcStartConversation(player, npc, "wod_rubina", message, responses);
            }
            else 
            {
                chat.chat(npc, player, message);
            }
            return SCRIPT_CONTINUE;
        }
        if (wod_rubina_condition_onReturnRancorNS(player, npc))
        {
            string_id message = new string_id(c_stringFile, "npc_turnin_enemies_confirm_nightsister");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "player_turnin_enemies_choose_nightsister");
                }
                utils.setScriptVar(player, "conversation.wod_rubina.branchId", 7);
                npcStartConversation(player, npc, "wod_rubina", message, responses);
            }
            else 
            {
                chat.chat(npc, player, message);
            }
            return SCRIPT_CONTINUE;
        }
        if (wod_rubina_condition_onReturnRancorSM(player, npc))
        {
            string_id message = new string_id(c_stringFile, "npc_turnin_enemies_confirm_singing_mountain");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "player_turnin_enemies_choose_singing_mountain");
                }
                utils.setScriptVar(player, "conversation.wod_rubina.branchId", 9);
                npcStartConversation(player, npc, "wod_rubina", message, responses);
            }
            else 
            {
                chat.chat(npc, player, message);
            }
            return SCRIPT_CONTINUE;
        }
        if (wod_rubina_condition_onReturnWisdomNS(player, npc))
        {
            string_id message = new string_id(c_stringFile, "npc_turnin_wisdom_confirm_nightsister");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "player_turnin_wisdom_choose_nightsister");
                }
                utils.setScriptVar(player, "conversation.wod_rubina.branchId", 11);
                npcStartConversation(player, npc, "wod_rubina", message, responses);
            }
            else 
            {
                chat.chat(npc, player, message);
            }
            return SCRIPT_CONTINUE;
        }
        if (wod_rubina_condition_onReturnWisdomSM(player, npc))
        {
            string_id message = new string_id(c_stringFile, "npc_turnin_wisdom_confirm_singing_mountain");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "player_turnin_wisdom_choose_singing_mountain");
                }
                utils.setScriptVar(player, "conversation.wod_rubina.branchId", 13);
                npcStartConversation(player, npc, "wod_rubina", message, responses);
            }
            else 
            {
                chat.chat(npc, player, message);
            }
            return SCRIPT_CONTINUE;
        }
        if (wod_rubina_condition_onReturnChest(player, npc))
        {
            string_id message = new string_id(c_stringFile, "npc_chest_return_greeting");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "player_chest_present_cylinder");
                }
                utils.setScriptVar(player, "conversation.wod_rubina.branchId", 15);
                npcStartConversation(player, npc, "wod_rubina", message, responses);
            }
            else 
            {
                chat.chat(npc, player, message);
            }
            return SCRIPT_CONTINUE;
        }
        if (wod_rubina_condition_onReturnLeftBehind(player, npc))
        {
            string_id message = new string_id(c_stringFile, "npc_cache_return_greeting");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "player_cache_report_guardians");
                }
                utils.setScriptVar(player, "conversation.wod_rubina.branchId", 19);
                npcStartConversation(player, npc, "wod_rubina", message, responses);
            }
            else 
            {
                chat.chat(npc, player, message);
            }
            return SCRIPT_CONTINUE;
        }
        if (wod_rubina_condition_hasQuestsActive(player, npc))
        {
            string_id message = new string_id(c_stringFile, "npc_task_busy");
            chat.chat(npc, player, message);
            return SCRIPT_CONTINUE;
        }
        wod_rubina_clearCompletedRepeatableQuests(player);
        if (wod_rubina_condition_walkabout2Finished(player, npc))
        {
            string_id message = new string_id(c_stringFile, "npc_intro_explain_infiltration_tasks");
            int numberOfResponses = 0;
            boolean hasResponse = false;
            boolean hasResponse0 = false;
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse0 = true;
            }
            boolean hasResponse1 = false;
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse1 = true;
            }
            boolean hasResponse2 = false;
            if (wod_rubina_condition__defaultCondition(player, npc))
            {
                ++numberOfResponses;
                hasResponse = true;
                hasResponse2 = true;
            }
            if (hasResponse)
            {
                int responseIndex = 0;
                string_id responses[] = new string_id[numberOfResponses];
                if (hasResponse0)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "player_task_request");
                }
                if (hasResponse1)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "player_info_request");
                }
                if (hasResponse2)
                {
                    responses[responseIndex++] = new string_id(c_stringFile, "player_status_ask");
                }
                utils.setScriptVar(player, "conversation.wod_rubina.branchId", 24);
                npcStartConversation(player, npc, "wod_rubina", message, responses);
            }
            else 
            {
                chat.chat(npc, player, message);
            }
            return SCRIPT_CONTINUE;
        }
        if (!wod_rubina_condition_walkabout2Finished(player, npc))
        {
            string_id message = new string_id(c_stringFile, "npc_unavailable");
            chat.chat(npc, player, message);
            return SCRIPT_CONTINUE;
        }
        chat.chat(npc, "Error:  All conditions for OnStartNpcConversation were false.");
        return SCRIPT_CONTINUE;
    }
    public int OnNpcConversationResponse(obj_id self, String conversationId, obj_id player, string_id response) throws InterruptedException
    {
        if (!conversationId.equals("wod_rubina"))
        {
            return SCRIPT_CONTINUE;
        }
        obj_id npc = self;
        int branchId = utils.getIntScriptVar(player, "conversation.wod_rubina.branchId");
        if (branchId == 1 && wod_rubina_handleBranch1(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 3 && wod_rubina_handleBranch3(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 5 && wod_rubina_handleBranch5(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 7 && wod_rubina_handleBranch7(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 9 && wod_rubina_handleBranch9(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 11 && wod_rubina_handleBranch11(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 13 && wod_rubina_handleBranch13(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 15 && wod_rubina_handleBranch15(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 16 && wod_rubina_handleBranch16(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 17 && wod_rubina_handleBranch17(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 19 && wod_rubina_handleBranch19(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 20 && wod_rubina_handleBranch20(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 21 && wod_rubina_handleBranch21(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 24 && wod_rubina_handleBranch24(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 25 && wod_rubina_handleBranch25(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 26 && wod_rubina_handleBranch26(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 27 && wod_rubina_handleBranch27(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 28 && wod_rubina_handleBranch28(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 30 && wod_rubina_handleBranch30(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 31 && wod_rubina_handleBranch31(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 33 && wod_rubina_handleBranch33(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 34 && wod_rubina_handleBranch34(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 36 && wod_rubina_handleBranch36(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 37 && wod_rubina_handleBranch37(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 38 && wod_rubina_handleBranch38(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 47 && wod_rubina_handleBranch47(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 49 && wod_rubina_handleBranch49(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 50 && wod_rubina_handleBranch50(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        if (branchId == 52 && wod_rubina_handleBranch52(player, npc, response) == SCRIPT_CONTINUE)
        {
            return SCRIPT_CONTINUE;
        }
        chat.chat(npc, "Error:  Fell through all branches and responses for OnNpcConversationResponse.");
        utils.removeScriptVar(player, "conversation.wod_rubina.branchId");
        return SCRIPT_CONTINUE;
    }
}

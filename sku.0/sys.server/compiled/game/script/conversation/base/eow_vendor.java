package script.conversation.base;

import script.library.chat;
import script.library.factions;
import script.library.gcw;
import script.library.holiday;
import script.library.static_item;
import script.library.utils;
import script.menu_info;
import script.obj_id;
import script.string_id;

public class eow_vendor extends conversation_base
{
    private static final int TOKEN_COUNT = 5;
    private static final String OFFER = "conversation.eowVendor.offer";
    private static final String CONFIRM = "conversation.eowVendor.confirm";
    private final boolean imperial;
    private final String enemyPlan;
    private final String token;

    // The game loader instantiates each superclass before loading its children.
    // Only a named faction specialist can start a conversation or exchange plans.
    public eow_vendor()
    {
        this("", false);
    }

    protected eow_vendor(String name, boolean imperial)
    {
        scriptName = name;
        conversation = "conversation." + name;
        c_stringFile = "conversation/" + name;
        this.imperial = imperial;
        enemyPlan = imperial ? "item_eow_rebel_battle_plans" : "item_eow_imperial_battle_plans";
        token = imperial ? gcw.GCW_IMPERIAL_TOKEN : gcw.GCW_REBEL_TOKEN;
    }

    private boolean active() throws InterruptedException
    {
        if (scriptName.isEmpty())
        {
            return false;
        }
        int stage = holiday.getEndgameStage();
        return holiday.isEndgameActive() && (stage == holiday.ENDGAME_STAGE_SCORE_FREEZE || stage == holiday.ENDGAME_STAGE_RESTART);
    }

    private boolean member(obj_id player) throws InterruptedException
    {
        // Aligned faction includes members on leave.
        return imperial ? factions.isImperial(player) : factions.isRebel(player);
    }

    private string_id line(String id)
    {
        return new string_id(c_stringFile, id);
    }

    public int OnInitialize(obj_id self) throws InterruptedException
    {
        return OnAttach(self);
    }

    public int OnAttach(obj_id self) throws InterruptedException
    {
        if (active())
        {
            return super.OnAttach(self);
        }
        clearCondition(self, CONDITION_CONVERSABLE);
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        if (active())
        {
            return super.OnObjectMenuRequest(self, player, menu);
        }
        clearCondition(self, CONDITION_CONVERSABLE);
        return SCRIPT_CONTINUE;
    }

    private void clearOffer(obj_id player) throws InterruptedException
    {
        utils.removeScriptVar(player, OFFER);
        utils.removeScriptVar(player, CONFIRM);
    }

    public int OnStartNpcConversation(obj_id self, obj_id player) throws InterruptedException
    {
        if (scriptName.isEmpty() || !isPlayer(player))
        {
            return SCRIPT_CONTINUE;
        }
        clearOffer(player);
        if (!active())
        {
            return SCRIPT_CONTINUE;
        }
        obj_id inventory = utils.getInventoryContainer(player);
        if (!isIdValid(inventory))
        {
            return SCRIPT_CONTINUE;
        }
        for (obj_id plan : utils.getContents(inventory, true))
        {
            if (!isIdValid(plan) || !enemyPlan.equals(getStaticItemName(plan)) || isInSecureTrade(plan))
            {
                continue;
            }
            if (!member(player))
            {
                boolean enemy = imperial ? factions.isRebel(player) : factions.isImperial(player);
                chat.chat(self, player, line(enemy ? "s_14" : "s_15"));
            }
            else if (npcStartConversation(player, self, scriptName, line("s_7"), new string_id[]{line("s_9")}))
            {
                utils.setScriptVar(player, OFFER, new obj_id[]{self, plan});
            }
            return SCRIPT_CONTINUE;
        }
        chat.chat(self, player, line("s_16"));
        return SCRIPT_CONTINUE;
    }

    public int OnNpcConversationResponse(obj_id self, String conversationId, obj_id player, string_id response) throws InterruptedException
    {
        if (scriptName.isEmpty() || !scriptName.equals(conversationId) || !isPlayer(player))
        {
            return SCRIPT_CONTINUE;
        }
        // Each reply is valid once, for the original officer and plan only.
        boolean offer = response != null && line("s_9").equals(response);
        obj_id[] trade = utils.getObjIdArrayScriptVar(player, offer ? OFFER : CONFIRM);
        clearOffer(player);
        if (trade == null || trade.length != 2 || trade[0] != self || !isIdValid(self)
                || !active() || !member(player) || !isIdValid(trade[1])
                || !enemyPlan.equals(getStaticItemName(trade[1])) || isInSecureTrade(trade[1])
                || !utils.isNestedWithin(trade[1], utils.getInventoryContainer(player)))
        {
            npcEndConversation(player);
            return SCRIPT_CONTINUE;
        }
        if (offer)
        {
            if (npcSpeak(player, line("s_11")) && npcSetConversationResponses(player, new string_id[]{line("s_13")}))
            {
                utils.setScriptVar(player, CONFIRM, trade);
            }
        }
        else if (response != null && line("s_13").equals(response) && exchange(player, trade[1]))
        {
            npcEndConversationWithMessage(player, line("s_18"));
        }
        else
        {
            npcEndConversation(player);
        }
        return SCRIPT_CONTINUE;
    }

    private boolean exchange(obj_id player, obj_id plan) throws InterruptedException
    {
        obj_id inventory = utils.getInventoryContainer(player);
        if (getVolumeFree(inventory) < 1)
        {
            sendSystemMessage(player, factions.SID_INVENTORY_FULL);
            return false;
        }
        if (!static_item.isStaticItem(token))
        {
            return false;
        }
        // Autostack is deferred. Verify the new stack before spending exactly one plan.
        obj_id reward = static_item.createNewItemFunction(token, inventory, TOKEN_COUNT);
        if (!isIdValid(reward))
        {
            return false;
        }
        if (getContainedBy(reward) == inventory && token.equals(getStaticItemName(reward)) && getCount(reward) == TOKEN_COUNT)
        {
            int count = getCount(plan);
            if (count > 1 ? setCount(plan, count - 1) : destroyObject(plan))
            {
                return true;
            }
        }
        if (!destroyObject(reward))
        {
            CustomerServiceLog("endgame", "Failed to roll back token stack " + reward + " for player " + player + " and plan " + plan);
        }
        return false;
    }
}

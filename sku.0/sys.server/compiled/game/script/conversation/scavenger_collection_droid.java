package script.conversation;

import script.*;
import script.library.ai_lib;
import script.library.badge;
import script.library.holiday;
import script.library.static_item;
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
    public static final int BRANCH_BAG = 4;
    public static final int BRANCH_CONFIRM_REBEL_DISK = 5;
    public static final int BRANCH_CONFIRM_IMPERIAL_DISK = 6;
    public static final int BRANCH_SWAP_TO_REBEL = 7;
    public static final int BRANCH_SWAP_TO_IMPERIAL = 8;
    public static final int BRANCH_CLUE = 10;
    // The collection's faction is the opposite of the disk's (collection_d eow_imperial_3 and eow_rebel_3).
    public static final String REBEL_DISK_3 = "item_eow_rebel_data_disk_3";
    public static final String IMPERIAL_DISK_3 = "item_eow_imperial_data_disk_3";
    public static final String REBEL_DISK_BADGE = "eow_imperial_3";
    public static final String IMPERIAL_DISK_BADGE = "eow_rebel_3";
    // The repeatable clue list: each droid line and the player's reply that asks for the next one.
    public static final String[][] CLUES =
    {
        {"s_60", "s_64"},
        {"s_66", "s_69"},
        {"s_71", "s_73"},
        {"s_75", "s_77"},
        {"s_79", "s_81"},
        {"s_83", "s_82"},
        {"s_84", null}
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
        // With the endgame holiday off the droid offers no conversation at all.
        if (!holiday.isEndgameActive())
        {
            clearCondition(self, CONDITION_CONVERSABLE);
            return SCRIPT_CONTINUE;
        }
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
        return utils.playerHasStaticItemInBankOrInventory(player, HUNT_BAG) || hasDisk(player, true) || hasDisk(player, false)
                || hasCompletedCollectionSlot(player, REBEL_DISK_BADGE) || hasCompletedCollectionSlot(player, IMPERIAL_DISK_BADGE);
    }
    // The disk #3 static items need an object template that no source gives yet, so they are not registered.
    // Until both are, the bag trade is not offered and the bag stays with the player.
    public boolean disksRegistered() throws InterruptedException
    {
        return static_item.isStaticItem(REBEL_DISK_3) && static_item.isStaticItem(IMPERIAL_DISK_3);
    }
    public boolean hasDisk(obj_id player, boolean rebelDisk) throws InterruptedException
    {
        return isIdValid(utils.getStaticItemInInventory(player, rebelDisk ? REBEL_DISK_3 : IMPERIAL_DISK_3));
    }
    // The exchange options: Imperial disk for Rebel (s_49 or s_61) and Rebel disk for Imperial (s_54 or s_63).
    public String[] withExchanges(obj_id player, String imperialToRebel, String rebelToImperial, String... others) throws InterruptedException
    {
        java.util.Vector<String> ids = new java.util.Vector<String>();
        if (hasDisk(player, false))
        {
            ids.add(imperialToRebel);
        }
        if (hasDisk(player, true))
        {
            ids.add(rebelToImperial);
        }
        for (String other : others)
        {
            ids.add(other);
        }
        return ids.toArray(new String[0]);
    }
    // Exchange one disk #3 for the other faction's disk #3. The new disk is created before the old one is taken.
    public boolean exchangeDisk(obj_id player, boolean toRebel) throws InterruptedException
    {
        if (!holiday.isEndgameActive())
        {
            return false;
        }
        obj_id oldDisk = utils.getStaticItemInInventory(player, toRebel ? IMPERIAL_DISK_3 : REBEL_DISK_3);
        obj_id inventory = utils.getInventoryContainer(player);
        if (!isIdValid(oldDisk) || !isIdValid(inventory))
        {
            return false;
        }
        obj_id newDisk = static_item.createNewItemFunction(toRebel ? REBEL_DISK_3 : IMPERIAL_DISK_3, inventory);
        if (!isIdValid(newDisk))
        {
            return false;
        }
        static_item.decrementStaticItem(oldDisk);
        CustomerServiceLog("eow_scavenger_hunt", "Player " + getFirstName(player) + "(" + player + ") exchanged " + (toRebel ? IMPERIAL_DISK_3 : REBEL_DISK_3) + " (" + oldDisk + ") for " + (toRebel ? REBEL_DISK_3 : IMPERIAL_DISK_3) + " (" + newDisk + ")");
        return true;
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
    // Trade one Bag of Scavenged Parts for the chosen disk #3 and its Scavenger Hunter badge.
    // Nothing is taken unless the holiday is still running and the disk was created.
    public boolean tradeBagForDisk(obj_id player, boolean rebelDisk) throws InterruptedException
    {
        if (!holiday.isEndgameActive() || !disksRegistered())
        {
            return false;
        }
        obj_id bag = utils.getStaticItemInInventory(player, HUNT_BAG);
        obj_id inventory = utils.getInventoryContainer(player);
        if (!isIdValid(bag) || !isIdValid(inventory))
        {
            return false;
        }
        obj_id disk = static_item.createNewItemFunction(rebelDisk ? REBEL_DISK_3 : IMPERIAL_DISK_3, inventory);
        if (!isIdValid(disk))
        {
            return false;
        }
        destroyObject(bag);
        badge.grantBadge(player, rebelDisk ? REBEL_DISK_BADGE : IMPERIAL_DISK_BADGE);
        CustomerServiceLog("eow_scavenger_hunt", "Player " + getFirstName(player) + "(" + player + ") traded a Bag of Scavenged Parts for " + (rebelDisk ? REBEL_DISK_3 : IMPERIAL_DISK_3) + " (" + disk + ")");
        return true;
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
        if (disksRegistered() && isIdValid(utils.getStaticItemInInventory(player, HUNT_BAG)))
        {
            utils.setScriptVar(player, BRANCH, BRANCH_BAG);
            npcStartConversation(player, npc, CONVO, new string_id(c_stringFile, "s_6"), responses(withExchanges(player, "s_61", "s_63", "s_8", "s_12", "s_18")));
            return SCRIPT_CONTINUE;
        }
        if (isReturningHunter(player))
        {
            utils.setScriptVar(player, BRANCH, BRANCH_RETURNING);
            prose_package pp = new prose_package();
            pp.stringId = new string_id(c_stringFile, "s_43");
            pp.actor.set(player);
            pp.target.set(npc);
            npcStartConversation(player, npc, CONVO, null, pp, (Object[])responses(withExchanges(player, "s_49", "s_54", "s_45", "s_47")));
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
        if (branchId == BRANCH_BAG && id.equals("s_8"))
        {
            speak(player, "s_10", BRANCH_CONFIRM_REBEL_DISK, "s_19", "s_18");
            return SCRIPT_CONTINUE;
        }
        if (branchId == BRANCH_BAG && id.equals("s_12"))
        {
            speak(player, "s_14", BRANCH_CONFIRM_IMPERIAL_DISK, "s_20", "s_18");
            return SCRIPT_CONTINUE;
        }
        if ((branchId == BRANCH_BAG || branchId == BRANCH_RETURNING) && (id.equals("s_49") || id.equals("s_61")))
        {
            speak(player, "s_50", BRANCH_SWAP_TO_REBEL, "s_52", "s_18");
            return SCRIPT_CONTINUE;
        }
        if ((branchId == BRANCH_BAG || branchId == BRANCH_RETURNING) && (id.equals("s_54") || id.equals("s_63")))
        {
            speak(player, "s_56", BRANCH_SWAP_TO_IMPERIAL, "s_58", "s_18");
            return SCRIPT_CONTINUE;
        }
        if (branchId == BRANCH_SWAP_TO_REBEL && id.equals("s_52") && exchangeDisk(player, true))
        {
            end(player, "s_53");
            return SCRIPT_CONTINUE;
        }
        if (branchId == BRANCH_SWAP_TO_IMPERIAL && id.equals("s_58") && exchangeDisk(player, false))
        {
            end(player, "s_59");
            return SCRIPT_CONTINUE;
        }
        if ((branchId == BRANCH_BAG || branchId == BRANCH_CONFIRM_REBEL_DISK || branchId == BRANCH_CONFIRM_IMPERIAL_DISK || branchId == BRANCH_SWAP_TO_REBEL || branchId == BRANCH_SWAP_TO_IMPERIAL) && id.equals("s_18"))
        {
            end(player, "s_24");
            return SCRIPT_CONTINUE;
        }
        if (branchId == BRANCH_CONFIRM_REBEL_DISK && id.equals("s_19") && tradeBagForDisk(player, true))
        {
            end(player, "s_21");
            return SCRIPT_CONTINUE;
        }
        if (branchId == BRANCH_CONFIRM_IMPERIAL_DISK && id.equals("s_20") && tradeBagForDisk(player, false))
        {
            end(player, "s_22");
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

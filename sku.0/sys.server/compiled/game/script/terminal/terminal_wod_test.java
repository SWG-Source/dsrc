package script.terminal;

import script.*;
import script.library.*;

public class terminal_wod_test extends script.base_script
{
    public static final String SCRIPT_VAR = "wod_frog";
    public static final String FAVOR_OBJVAR = "wod_prologue_quests";
    public static final String REWARD_BAG_OBJVAR = "wod_frog.reward_bag";
    public static final String NS_VENDOR_TABLE = "datatables/item/vendor/wod_ns_vendor.iff";
    public static final String SM_VENDOR_TABLE = "datatables/item/vendor/wod_sm_vendor.iff";

    public static final String[] MAIN_OPTIONS =
    {
        "WOD Status",
        "Rubina and Prologue",
        "Nightsister Quests",
        "Singing Mountain Quests",
        "Warps",
        "Boss Testing",
        "Test Rewards",
        "Reset and Cleanup"
    };

    public static final String[] PROLOGUE_QUESTS =
    {
        "wod_prologue_walkabout_01", "wod_prologue_walkabout_02",
        "wod_prologue_herb_gathering", "wod_prologue_kill_rancor",
        "wod_prologue_kill_spider_clan", "wod_outcast_1", "wod_outcast_2",
        "wod_outcast_3", "wod_outcast_4", "wod_outcast_5", "wod_outcast_6",
        "wod_outcast_7", "wod_rubina_goto_ns", "wod_rubina_goto_sm",
        "wod_rubina_chest", "wod_left_behind"
    };

    public static final String[] NS_QUESTS =
    {
        "wod_themepark_ns_recon", "wod_themepark_ns_kill_clan",
        "wod_themepark_ns_kill_spiderclan", "wod_themepark_ns_fishing",
        "wod_themepark_ns_hunting", "wod_themepark_ns_herb_gathering",
        "wod_themepark_ns_rancor_tamer", "wod_themepark_ns_ehs_1",
        "wod_themepark_ns_lost_e01", "wod_themepark_ns_lost_e02",
        "wod_themepark_ns_whole_truth_01", "wod_themepark_ns_whole_truth_02",
        "wod_ns_repair_alter_01", "wod_ns_repair_alter_02",
        "wod_ns_repair_alter_03", "wod_ns_repair_alter_04",
        "wod_ns_ghost_reward", "wod_sister1", "wod_sister2", "wod_sister3",
        "wod_kyrisa_boss_fight_ns", "wod_queen_mother_boss_fight_ns"
    };

    public static final String[] SM_QUESTS =
    {
        "wod_themepark_sm_recon", "wod_themepark_sm_kill_clan",
        "wod_themepark_sm_kill_spiderclan", "wod_themepark_sm_fishing",
        "wod_themepark_sm_hunting", "wod_themepark_sm_rancor_tamer",
        "wod_themepark_sm_whole_truth_01", "wod_themepark_sm_whole_truth_02",
        "wod_themepark_herb_gathering", "wod_themepark_herb_gathering_fail",
        "wod_themepark_ehs_1", "wod_themepark_lost_e01", "wod_themepark_lost_e02",
        "wod_themepark_first_sister_boss_fight", "wod_sm_repair_alter_01",
        "wod_sm_repair_alter_02", "wod_sm_repair_alter_03", "wod_sm_repair_alter_04",
        "wod_sm_ghost_reward", "wod_kyrisa_boss_fight", "wod_queen_mother_boss_fight"
    };

    public static final String[] ALL_QUESTS =
    {
        "wod_kyrisa_boss_fight_ns", "wod_kyrisa_boss_fight", "wod_left_behind",
        "wod_ns_ghost_reward", "wod_ns_repair_alter_01", "wod_ns_repair_alter_02",
        "wod_ns_repair_alter_03", "wod_ns_repair_alter_04", "wod_outcast_1",
        "wod_outcast_2", "wod_outcast_3", "wod_outcast_4", "wod_outcast_5",
        "wod_outcast_6", "wod_outcast_7", "wod_prologue_herb_gathering",
        "wod_prologue_kill_rancor", "wod_prologue_kill_spider_clan",
        "wod_prologue_walkabout_01", "wod_prologue_walkabout_02",
        "wod_queen_mother_boss_fight_ns", "wod_queen_mother_boss_fight",
        "wod_rubina_chest", "wod_rubina_goto_ns", "wod_rubina_goto_sm",
        "wod_sister1", "wod_sister2", "wod_sister3", "wod_sm_ghost_reward",
        "wod_sm_repair_alter_01", "wod_sm_repair_alter_02", "wod_sm_repair_alter_03",
        "wod_sm_repair_alter_04", "wod_themepark_ehs_1",
        "wod_themepark_first_sister_boss_fight", "wod_themepark_herb_gathering_fail",
        "wod_themepark_herb_gathering", "wod_themepark_lost_e01",
        "wod_themepark_lost_e02", "wod_themepark_ns_ehs_1",
        "wod_themepark_ns_fishing", "wod_themepark_ns_herb_gathering",
        "wod_themepark_ns_hunting", "wod_themepark_ns_kill_clan",
        "wod_themepark_ns_kill_spiderclan", "wod_themepark_ns_lost_e01",
        "wod_themepark_ns_lost_e02", "wod_themepark_ns_rancor_tamer",
        "wod_themepark_ns_recon", "wod_themepark_ns_whole_truth_01",
        "wod_themepark_ns_whole_truth_02", "wod_themepark_sm_fishing",
        "wod_themepark_sm_hunting", "wod_themepark_sm_kill_clan",
        "wod_themepark_sm_kill_spiderclan", "wod_themepark_sm_rancor_tamer",
        "wod_themepark_sm_recon", "wod_themepark_sm_whole_truth_01",
        "wod_themepark_sm_whole_truth_02"
    };

    public static final String[] TOKEN_ITEMS =
    {
        "item_wod_token_1", "item_wod_token_2", "item_wod_token_3",
        "item_wod_token_4", "item_wod_token_5"
    };

    public static final String[] TREE_SCHEMATICS =
    {
        "item_wod_pro_tree_01_schematic", "item_wod_pro_tree_02_schematic",
        "item_wod_pro_tree_03_schematic", "item_wod_pro_tree_04_schematic",
        "item_wod_pro_tree_05_schematic", "item_wod_pro_tree_06_schematic",
        "item_wod_pro_tree_07_schematic", "item_wod_pro_tree_08_schematic",
        "item_wod_pro_tree_09_schematic", "item_wod_pro_tree_10_schematic",
        "item_wod_pro_tree_11_schematic", "item_wod_pro_tree_12_schematic"
    };

    public static final String[] BOSS_REWARDS =
    {
        "item_wod_bossloot_ns_backpack", "item_wod_bossloot_ns_bracer",
        "item_wod_bossloot_smc_backpack", "item_wod_bossloot_smc_bicep_l",
        "item_wod_bossloot_smc_bicep_r", "item_wod_bossloot_smc_bracer_l",
        "item_wod_bossloot_smc_bracer_r"
    };

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (canUse(player))
        {
            mi.addRootMenu(menu_info_types.ITEM_USE, new string_id("", ""));
        }
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item == menu_info_types.ITEM_USE)
        {
            if (canUse(player))
            {
                showMainMenu(player);
            }
            else
            {
                sendSystemMessageTestingOnly(player, "The WOD test terminal is disabled for this character.");
            }
        }
        return SCRIPT_CONTINUE;
    }

    public boolean canUse(obj_id player) throws InterruptedException
    {
        return isIdValid(player) && isPlayer(player) && isGod(player) && getGodLevel(player) >= 50;
    }

    public void showMainMenu(obj_id player) throws InterruptedException
    {
        showList(player, "Select a Witches of Dathomir testing area.", "WOD Test Terminal", MAIN_OPTIONS, "handleMainMenu");
    }

    public int handleMainMenu(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validSelection(player, params, MAIN_OPTIONS.length))
        {
            cleanScriptVars(player);
            return SCRIPT_CONTINUE;
        }
        int idx = sui.getListboxSelectedRow(params);
        switch (idx)
        {
            case 0: showStatus(player); break;
            case 1: showPrologueMenu(player); break;
            case 2: showQuestMenu(player, "Nightsister", NS_QUESTS); break;
            case 3: showQuestMenu(player, "Singing Mountain", SM_QUESTS); break;
            case 4: showWarpMenu(player); break;
            case 5: showBossTestMenu(player); break;
            case 6: showRewardMenu(player); break;
            case 7: showResetMenu(player); break;
            default: cleanScriptVars(player); break;
        }
        return SCRIPT_CONTINUE;
    }

    public void showStatus(obj_id player) throws InterruptedException
    {
        int favor = hasObjVar(player, FAVOR_OBJVAR) ? getIntObjVar(player, FAVOR_OBJVAR) : 0;
        int active = 0;
        int complete = 0;
        for (String quest : ALL_QUESTS)
        {
            if (isQuestActive(player, quest)) active++;
            else if (groundquests.hasCompletedQuest(player, quest)) complete++;
        }
        String prompt = "Rubina influence: " + favor + " (-8 Singing Mountain / +8 Nightsister)\n" +
            "Active WOD quests: " + active + "\nCompleted WOD quests: " + complete + "\n\n" +
            "Nightsister herb flag: " + yesNo(hasObjVar(player, "wod_themepark_ns_herbs")) + "\n" +
            "Singing Mountain herb flag: " + yesNo(hasObjVar(player, "wod_themepark_sm_herbs")) + "\n" +
            "Altar cooldown: " + yesNo(hasObjVar(player, "wod.altarTimeout")) + "\n\n" +
            "Open a quest group to see each quest's exact state.";
        sui.msgbox(getSelf(), player, prompt, sui.OK_ONLY, "WOD Character State", "handleReturnToMain");
    }

    public int handleReturnToMain(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (canUse(player)) showMainMenu(player);
        return SCRIPT_CONTINUE;
    }

    public void showPrologueMenu(obj_id player) throws InterruptedException
    {
        String[] options =
        {
            "Set Rubina influence to +8 (Nightsister)",
            "Set Rubina influence to 0 (Neutral)",
            "Set Rubina influence to -8 (Singing Mountain)",
            "Prologue and Rubina Quests"
        };
        showList(player, "Influence presets do not grant or complete a destination quest.", "Rubina and Prologue", options, "handlePrologueMenu");
    }

    public int handlePrologueMenu(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validSelection(player, params, 4)) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        if (idx == 3)
        {
            showQuestMenu(player, "Prologue and Rubina", PROLOGUE_QUESTS);
            return SCRIPT_CONTINUE;
        }
        int oldFavor = hasObjVar(player, FAVOR_OBJVAR) ? getIntObjVar(player, FAVOR_OBJVAR) : 0;
        int newFavor = idx == 0 ? 8 : (idx == 1 ? 0 : -8);
        setObjVar(player, FAVOR_OBJVAR, newFavor);
        logAction(player, "Rubina influence " + oldFavor + " -> " + newFavor);
        sendSystemMessageTestingOnly(player, "Rubina influence set to " + newFavor + ".");
        showPrologueMenu(player);
        return SCRIPT_CONTINUE;
    }

    public void showQuestMenu(obj_id player, String groupName, String[] quests) throws InterruptedException
    {
        utils.setScriptVar(player, SCRIPT_VAR + ".questGroup", groupName);
        String[] rows = new String[quests.length];
        for (int i = 0; i < quests.length; i++)
        {
            rows[i] = questStatus(player, quests[i]) + " " + quests[i];
        }
        showList(player, "Select a quest. Grant never completes tasks; clear removes only the selected quest.", groupName + " Quests", rows, "handleQuestSelect");
    }

    public int handleQuestSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!canUse(player)) return SCRIPT_CONTINUE;
        String group = utils.getStringScriptVar(player, SCRIPT_VAR + ".questGroup");
        String[] quests = getQuestGroup(group);
        if (!validSelection(player, params, quests.length))
        {
            showMainMenu(player);
            return SCRIPT_CONTINUE;
        }
        String quest = quests[sui.getListboxSelectedRow(params)];
        utils.setScriptVar(player, SCRIPT_VAR + ".selectedQuest", quest);
        String[] actions = { "Grant quest", "Clear quest" };
        showList(player, "Current state: " + questStatus(player, quest), quest, actions, "handleQuestAction");
        return SCRIPT_CONTINUE;
    }

    public int handleQuestAction(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validSelection(player, params, 2)) return SCRIPT_CONTINUE;
        String quest = utils.getStringScriptVar(player, SCRIPT_VAR + ".selectedQuest");
        if (quest == null || quest.length() == 0) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        if (idx == 0)
        {
            if (isQuestActive(player, quest) || groundquests.hasCompletedQuest(player, quest))
            {
                sendSystemMessageTestingOnly(player, quest + " is already active or complete. Clear it before granting again.");
            }
            else
            {
                groundquests.grantQuest(player, "quest/" + quest);
                logAction(player, "Granted quest " + quest);
                sendSystemMessageTestingOnly(player, "Granted " + quest + ".");
            }
            returnToQuestGroup(player);
        }
        else
        {
            sui.msgbox(getSelf(), player, "Clear only this quest?\n\n" + quest, sui.YES_NO, "Confirm WOD Quest Clear", "handleConfirmQuestClear");
        }
        return SCRIPT_CONTINUE;
    }

    public int handleConfirmQuestClear(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (sui.getIntButtonPressed(params) == sui.BP_OK && canUse(player))
        {
            String quest = utils.getStringScriptVar(player, SCRIPT_VAR + ".selectedQuest");
            if (quest != null && quest.length() > 0)
            {
                groundquests.clearQuest(player, "quest/" + quest);
                logAction(player, "Cleared quest " + quest);
                sendSystemMessageTestingOnly(player, "Cleared " + quest + ".");
            }
        }
        returnToQuestGroup(player);
        return SCRIPT_CONTINUE;
    }

    public void returnToQuestGroup(obj_id player) throws InterruptedException
    {
        String group = utils.getStringScriptVar(player, SCRIPT_VAR + ".questGroup");
        showQuestMenu(player, group, getQuestGroup(group));
    }

    public String[] getQuestGroup(String group)
    {
        if ("Nightsister".equals(group)) return NS_QUESTS;
        if ("Singing Mountain".equals(group)) return SM_QUESTS;
        return PROLOGUE_QUESTS;
    }

    public void showWarpMenu(obj_id player) throws InterruptedException
    {
        String[] options =
        {
            "Rubina",
            "Nightsister Stronghold Exterior",
            "Singing Mountain Stronghold Exterior"
        };
        showList(player, "All destinations are verified exterior buildout locations.", "WOD Warps", options, "handleWarpMenu");
    }

    public int handleWarpMenu(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validSelection(player, params, 3)) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        if (idx == 0) warpPlayer(player, "dathomir", -3177, 21, 3184, null, 0, 0, 0, "", false);
        else if (idx == 1) warpPlayer(player, "dathomir", -4086, 131, -136, null, 0, 0, 0, "", false);
        else warpPlayer(player, "dathomir", 164, 430, 4489, null, 0, 0, 0, "", false);
        logAction(player, "Warped to WOD destination index " + idx);
        return SCRIPT_CONTINUE;
    }

    public void showBossTestMenu(obj_id player) throws InterruptedException
    {
        String[] options =
        {
            "Warp to Kyrisa (Mutant Rancor)",
            "Warp to Spiderclan Matron (Spider Queen)"
        };
        showList(player,
            "These warps lead to the production boss NPCs. Form a group, speak to the NPC, and choose the god-mode boss test response. Boss tests do not alter quests.",
            "WOD Boss Testing", options, "handleBossTestMenu");
    }

    public int handleBossTestMenu(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validSelection(player, params, 2)) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        obj_id building = obj_id.getObjId(idx == 0 ? 4115630 : 9725637);
        String cellName = idx == 0 ? "r11" : "r27";
        if (!isIdValid(building) || !exists(building))
        {
            sendSystemMessageTestingOnly(player, "The WOD boss cave is not currently available. No quest state was changed.");
            logAction(player, "Boss test warp failed: missing building " + building);
            return SCRIPT_CONTINUE;
        }
        obj_id cell = getCellId(building, cellName);
        if (!isIdValid(cell) || !exists(cell))
        {
            sendSystemMessageTestingOnly(player, "The WOD boss cave cell is not currently available. No quest state was changed.");
            logAction(player, "Boss test warp failed: missing cell " + cellName + " in " + building);
            return SCRIPT_CONTINUE;
        }
        location world = getLocation(building);
        if (idx == 0)
        {
            warpPlayer(player, world.area, world.x, world.y, world.z, building, cellName, -83.0f, -101.0f, -105.0f, "", false);
            logAction(player, "Warped to Kyrisa for quest-neutral mutant rancor testing");
        }
        else
        {
            warpPlayer(player, world.area, world.x, world.y, world.z, building, cellName, 25.0f, -67.0f, -75.0f, "", false);
            logAction(player, "Warped to Spiderclan Matron for quest-neutral spider queen testing");
        }
        return SCRIPT_CONTINUE;
    }

    public void showRewardMenu(obj_id player) throws InterruptedException
    {
        String[] options =
        {
            "WOD Tokens", "Tree Schematics", "Nightsister Vendor Items",
            "Singing Mountain Vendor Items", "Boss Rewards"
        };
        showList(player, "Tokens and boss rewards go directly to inventory. Other items are placed in a dedicated WOD Test Rewards bag.", "WOD Test Rewards", options, "handleRewardMenu");
    }

    public int handleRewardMenu(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validSelection(player, params, 5)) return SCRIPT_CONTINUE;
        int category = sui.getListboxSelectedRow(params);
        String[] items;
        String title;
        if (category == 0) { items = TOKEN_ITEMS; title = "WOD Tokens"; }
        else if (category == 1) { items = TREE_SCHEMATICS; title = "Tree Schematics"; }
        else if (category == 2) { items = dataTableGetStringColumn(NS_VENDOR_TABLE, "item"); title = "Nightsister Vendor Items"; }
        else if (category == 3) { items = dataTableGetStringColumn(SM_VENDOR_TABLE, "item"); title = "Singing Mountain Vendor Items"; }
        else { items = BOSS_REWARDS; title = "Boss Rewards"; }
        if (items == null || items.length == 0)
        {
            sendSystemMessageTestingOnly(player, "No reward definitions were found for " + title + ".");
            showRewardMenu(player);
            return SCRIPT_CONTINUE;
        }
        utils.setScriptVar(player, SCRIPT_VAR + ".rewardCategory", category);
        showList(player, "Select one static item to issue.", title, getRewardDisplayItems(items), "handleRewardSelect");
        return SCRIPT_CONTINUE;
    }

    public String[] getRewardDisplayItems(String[] itemNames) throws InterruptedException
    {
        String[] displayItems = new String[itemNames.length];
        for (int i = 0; i < itemNames.length; i++)
        {
            String localizedName = localize(new string_id("static_item_n", itemNames[i]));
            if (localizedName == null || localizedName.length() == 0)
            {
                localizedName = "[MISSING NAME]";
            }
            displayItems[i] = localizedName + "  { " + itemNames[i] + " }";
        }
        return displayItems;
    }

    public int handleRewardSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!canUse(player)) return SCRIPT_CONTINUE;
        int category = utils.getIntScriptVar(player, SCRIPT_VAR + ".rewardCategory");
        String[] items = getRewardItems(category);
        if (!validSelection(player, params, items.length)) return SCRIPT_CONTINUE;
        String itemName = items[sui.getListboxSelectedRow(params)];
        obj_id destination;
        if (category == 0 || category == 4)
        {
            destination = utils.getInventoryContainer(player);
            if (!isIdValid(destination))
            {
                sendSystemMessageTestingOnly(player, "Unable to find the character inventory for this WOD reward.");
                return SCRIPT_CONTINUE;
            }
        }
        else
        {
            destination = getRewardBag(player, true);
            if (!isIdValid(destination))
            {
                sendSystemMessageTestingOnly(player, "Unable to create the WOD Test Rewards bag. Make room in inventory.");
                return SCRIPT_CONTINUE;
            }
        }
        obj_id item = category == 0
            ? static_item.createNewItemFunction(itemName, destination, 100)
            : static_item.createNewItemFunction(itemName, destination);
        if (isIdValid(item))
        {
            setObjVar(item, "frog.item", 1);
            if (category == 0)
            {
                logAction(player, "Issued 100 of static item " + itemName + " directly to inventory");
                sendSystemMessageTestingOnly(player, "Issued 100 " + itemName + " tokens directly to inventory.");
            }
            else if (category == 4)
            {
                logAction(player, "Issued boss reward static item " + itemName + " directly to inventory");
                sendSystemMessageTestingOnly(player, "Issued boss reward " + itemName + " directly to inventory.");
            }
            else
            {
                logAction(player, "Issued static item " + itemName);
                sendSystemMessageTestingOnly(player, "Issued " + itemName + " to the WOD Test Rewards bag.");
            }
        }
        else
        {
            sendSystemMessageTestingOnly(player, "FAILED to issue " + itemName + ". Its master-item or object-template definition may be missing.");
        }
        return SCRIPT_CONTINUE;
    }

    public String[] getRewardItems(int category) throws InterruptedException
    {
        if (category == 0) return TOKEN_ITEMS;
        if (category == 1) return TREE_SCHEMATICS;
        if (category == 2) return dataTableGetStringColumn(NS_VENDOR_TABLE, "item");
        if (category == 3) return dataTableGetStringColumn(SM_VENDOR_TABLE, "item");
        return BOSS_REWARDS;
    }

    public obj_id getRewardBag(obj_id player, boolean create) throws InterruptedException
    {
        if (hasObjVar(player, REWARD_BAG_OBJVAR))
        {
            obj_id existing = getObjIdObjVar(player, REWARD_BAG_OBJVAR);
            if (isIdValid(existing) && exists(existing)) return existing;
            removeObjVar(player, REWARD_BAG_OBJVAR);
        }
        if (!create) return null;
        obj_id bag = createObjectInInventoryAllowOverload("object/tangible/test/qabag.iff", player);
        if (isIdValid(bag))
        {
            setName(bag, "WOD Test Rewards - contents may be deleted");
            setObjVar(bag, REWARD_BAG_OBJVAR, 1);
            setObjVar(player, REWARD_BAG_OBJVAR, bag);
        }
        return bag;
    }

    public void showResetMenu(obj_id player) throws InterruptedException
    {
        String[] options =
        {
            "Reset all WOD progression",
            "Delete WOD Test Rewards bag"
        };
        showList(player, "These actions require confirmation. Collections, learned schematics, and non-WOD state are preserved.", "WOD Reset and Cleanup", options, "handleResetMenu");
    }

    public int handleResetMenu(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validSelection(player, params, 2)) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        if (idx == 0)
        {
            sui.msgbox(getSelf(), player,
                "Clear all 59 WOD quests and remove Rubina influence, both herb flags, and the altar cooldown?\n\nCollections, learned schematics, non-WOD quests, and inventory are not changed.",
                sui.YES_NO, "Confirm Complete WOD Reset", "handleConfirmProgressReset");
        }
        else
        {
            sui.msgbox(getSelf(), player,
                "Delete the tagged WOD Test Rewards bag and everything currently inside it?",
                sui.YES_NO, "Confirm WOD Reward Cleanup", "handleConfirmRewardCleanup");
        }
        return SCRIPT_CONTINUE;
    }

    public int handleConfirmProgressReset(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (sui.getIntButtonPressed(params) == sui.BP_OK && canUse(player))
        {
            for (String quest : ALL_QUESTS)
            {
                groundquests.clearQuest(player, "quest/" + quest);
            }
            removeIfPresent(player, FAVOR_OBJVAR);
            removeIfPresent(player, "wod_themepark_ns_herbs");
            removeIfPresent(player, "wod_themepark_sm_herbs");
            removeIfPresent(player, "wod.altarTimeout");
            logAction(player, "Reset all WOD progression");
            sendSystemMessageTestingOnly(player, "WOD progression reset. Collections and learned schematics were preserved.");
        }
        showMainMenu(player);
        return SCRIPT_CONTINUE;
    }

    public int handleConfirmRewardCleanup(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (sui.getIntButtonPressed(params) == sui.BP_OK && canUse(player))
        {
            obj_id bag = getRewardBag(player, false);
            if (isIdValid(bag) && exists(bag)) destroyObject(bag);
            removeIfPresent(player, REWARD_BAG_OBJVAR);
            logAction(player, "Deleted WOD Test Rewards bag");
            sendSystemMessageTestingOnly(player, "WOD Test Rewards bag deleted.");
        }
        showMainMenu(player);
        return SCRIPT_CONTINUE;
    }

    public boolean isQuestActive(obj_id player, String quest) throws InterruptedException
    {
        return questIsQuestActive(questGetQuestId("quest/" + quest), player);
    }

    public String questStatus(obj_id player, String quest) throws InterruptedException
    {
        if (isQuestActive(player, quest)) return "[ACTIVE]";
        if (groundquests.hasCompletedQuest(player, quest)) return "[COMPLETE]";
        return "[NOT STARTED]";
    }

    public String yesNo(boolean value)
    {
        return value ? "Yes" : "No";
    }

    public void removeIfPresent(obj_id target, String name) throws InterruptedException
    {
        if (hasObjVar(target, name)) removeObjVar(target, name);
    }

    public boolean validSelection(obj_id player, dictionary params, int length) throws InterruptedException
    {
        if (params == null || params.isEmpty() || !canUse(player)) return false;
        if (sui.getIntButtonPressed(params) == sui.BP_CANCEL) return false;
        int idx = sui.getListboxSelectedRow(params);
        return idx >= 0 && idx < length;
    }

    public void showList(obj_id player, String prompt, String title, String[] rows, String handler) throws InterruptedException
    {
        closeOldWindow(player);
        int pid = sui.listbox(getSelf(), player, prompt, sui.OK_CANCEL, title, rows, handler, true, false);
        if (pid > -1) utils.setScriptVar(player, SCRIPT_VAR + ".pid", pid);
    }

    public void closeOldWindow(obj_id player) throws InterruptedException
    {
        if (utils.hasScriptVar(player, SCRIPT_VAR + ".pid"))
        {
            forceCloseSUIPage(utils.getIntScriptVar(player, SCRIPT_VAR + ".pid"));
            utils.removeScriptVar(player, SCRIPT_VAR + ".pid");
        }
    }

    public void cleanScriptVars(obj_id player) throws InterruptedException
    {
        closeOldWindow(player);
        utils.removeScriptVarTree(player, SCRIPT_VAR);
    }

    public void logAction(obj_id player, String action) throws InterruptedException
    {
        CustomerServiceLog("wodFrog", "User: (" + player + ") " + getName(player) + " - " + action);
    }
}

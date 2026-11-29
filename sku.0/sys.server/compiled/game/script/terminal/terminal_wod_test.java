package script.terminal;

import script.*;
import script.library.*;

public class terminal_wod_test extends script.base_script
{
    public static final String SCRIPT_VAR = "wod_frog";
    public static final String FAVOR_OBJVAR = "wod_prologue_quests";
    public static final String REWARD_BAG_OBJVAR = "wod_frog.reward_bag";
    public static final String CRAFTING_QA_BAG_OBJVAR = "crafting_qa.bag";
    public static final String CRAFTING_QA_ITEM_OBJVAR = "crafting_qa.item";
    public static final String PUBLIC_CRAFTING_OBJVAR = "wod_frog.public_crafting";
    public static final String CRAFTING_QA_COOLDOWN = SCRIPT_VAR + ".craftingQaCooldown";
    public static final int CRAFTING_QA_RESOURCE_AMOUNT = 100000;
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
        "Crafting QA",
        "Reset and Cleanup"
    };

    public static final String[] CRAFTING_QA_OPTIONS =
    {
        "Character Presets",
        "Crafting Equipment",
        "Best Resources",
        "WOD Schematics",
        "WOD Crafting Status",
        "WOD Crafting Warps",
        "Altar Requirements",
        "Cleanup QA Supplies"
    };

    public static final String[] RESOURCE_CATEGORIES =
    {
        "Creature Resources", "Flora Resources", "Chemical", "Water",
        "Mineral", "Gas", "Energy", "Asteroid"
    };

    public static final String[] RESOURCE_BASE_TYPES =
    {
        "creature_resources", "flora_resources", "chemical", "water",
        "mineral", "gas", "energy", "Asteroid"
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

    public static final String[] NS_CLOTHING_SCHEMATICS =
    {
        "item_wod_ns_boots", "item_wod_ns_shroud", "item_wod_ns_pest_leggings",
        "item_wod_ns_scou_leggings", "item_wod_ns_wrap", "item_wod_ns_mantle",
        "item_wod_ns_havoc", "item_wod_ns_hood", "item_wod_ns_tarn_shroud"
    };

    public static final String[] SMC_CLOTHING_SCHEMATICS =
    {
        "item_wod_smc_boots", "item_wod_smc_wrap", "item_wod_smc_shroud",
        "item_wod_smc_mantle", "item_wod_smc_skirt_1", "item_wod_smc_skirt_2",
        "item_wod_smc_skirt_3", "item_wod_smc_guard", "item_wod_smc_hood",
        "item_schematic_wod_sm_mask_01"
    };

    public static final String[] WOD_STRUCTURE_SCHEMATICS =
    {
        "item_wod_ns_schematic_maiden", "item_wod_ns_schematic_mother",
        "item_wod_ns_schematic_crone", "item_wod_ns_schematic_tower",
        "item_wod_ns_schematic_gate", "item_wod_ns_schematic_hut",
        "item_wod_ns_schematic_fence", "item_wod_smc_schematic_stones",
        "item_wod_smc_schematic_tril", "item_wod_smc_schematic_hut",
        "item_wod_smc_schematic_wall"
    };

    public static final String[] WOD_OTHER_SCHEMATICS =
    {
        "item_wod_ns_schematic_crafting",
        "wod_potted_plant_schem_01", "wod_potted_plant_schem_02",
        "wod_potted_plant_schem_03", "wod_potted_plant_schem_04",
        "wod_potted_plant_schem_05", "wod_potted_plant_schem_06",
        "wod_potted_plant_schem_07", "wod_potted_plant_schem_08",
        "wod_potted_plant_schem_09"
    };

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info mi) throws InterruptedException
    {
        if (canUse(player) || canUsePublicCrafting(player))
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
            else if (canUsePublicCrafting(player))
            {
                showCraftingQaMenu(player);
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

    public boolean canUsePublicCrafting(obj_id player) throws InterruptedException
    {
        if (!isIdValid(player) || !isPlayer(player) || !hasObjVar(getSelf(), PUBLIC_CRAFTING_OBJVAR) ||
            getIntObjVar(getSelf(), PUBLIC_CRAFTING_OBJVAR) != 1)
        {
            return false;
        }
        // Reuse the established test-center gate so production configs remain closed by default.
        String enabled = toLower(getConfigSetting("CharacterBuilder", "builderEnabled"));
        return enabled != null && (enabled.equals("true") || enabled.equals("1"));
    }

    public boolean canUseCraftingQa(obj_id player) throws InterruptedException
    {
        return canUse(player) || canUsePublicCrafting(player);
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
            case 7: showCraftingQaMenu(player); break;
            case 8: showResetMenu(player); break;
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

    public void showCraftingQaMenu(obj_id player) throws InterruptedException
    {
        if (!canUseCraftingQa(player)) return;
        showList(player,
            "Prepare a disposable test character, then perform the real crafting and quest steps. This terminal never creates finished WOD products or advances quests.",
            "Crafting QA", CRAFTING_QA_OPTIONS, "handleCraftingQaMenu");
    }

    public int handleCraftingQaMenu(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, CRAFTING_QA_OPTIONS.length)) return SCRIPT_CONTINUE;
        switch (sui.getListboxSelectedRow(params))
        {
            case 0: showCraftingProfessionMenu(player); break;
            case 1: showCraftingEquipmentMenu(player); break;
            case 2: showBestResourceCategories(player); break;
            case 3: showWodSchematicCategories(player); break;
            case 4: showCraftingQaStatus(player); break;
            case 5: showCraftingQaWarps(player); break;
            case 6: showAltarRequirements(player); break;
            case 7: confirmCraftingQaCleanup(player); break;
            default: cleanScriptVars(player); break;
        }
        return SCRIPT_CONTINUE;
    }

    public void showCraftingProfessionMenu(obj_id player) throws InterruptedException
    {
        String[] options =
        {
            "Level 90 Domestic Trader",
            "Level 90 Structures Trader",
            "Level 90 Entertainer"
        };
        showList(player,
            "WARNING: A preset replaces the character's current ground profession, level progression, and expertise. Use a disposable test character.",
            "Crafting QA Character Presets", options, "handleCraftingProfessionSelect");
    }

    public int handleCraftingProfessionSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, 3)) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        String[] labels = { "Domestic Trader", "Structures Trader", "Entertainer" };
        utils.setScriptVar(player, SCRIPT_VAR + ".craftingProfession", idx);
        sui.msgbox(getSelf(), player,
            "Replace this character's current ground profession with a level 90 " + labels[idx] + "?\n\nThis cannot restore the previous skill or expertise allocation.",
            sui.YES_NO, "Confirm QA Profession Change", "handleConfirmCraftingProfession");
        return SCRIPT_CONTINUE;
    }

    public int handleConfirmCraftingProfession(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (sui.getIntButtonPressed(params) != sui.BP_OK || !canUseCraftingQa(player))
        {
            showCraftingQaMenu(player);
            return SCRIPT_CONTINUE;
        }
        int idx = utils.getIntScriptVar(player, SCRIPT_VAR + ".craftingProfession");
        String[] templates = { "trader_0a", "trader_0b", "entertainer_1a" };
        String[] labels = { "Domestic Trader", "Structures Trader", "Entertainer" };
        if (idx < 0 || idx >= templates.length) return SCRIPT_CONTINUE;
        String oldTemplate = getSkillTemplate(player);
        revokeGroundProfessionSkills(player);
        int combatXp = getExperiencePoints(player, "combat_general");
        if (combatXp != 0) grantExperiencePoints(player, "combat_general", -combatXp);
        skill.recalcPlayerPools(player, true);
        setSkillTemplate(player, templates[idx]);
        respec.autoLevelPlayer(player, 90, false);
        utils.fullExpertiseReset(player, true);
        skill.setPlayerStatsForLevel(player, 90);
        expertise.autoAllocateExpertiseByLevel(player, false);
        removeIfPresent(player, "expertise_reset");
        logCraftingQa(player, "Profession preset " + oldTemplate + " -> " + templates[idx]);
        sendSystemMessageTestingOnly(player, "Crafting QA preset applied: level 90 " + labels[idx] + ".");
        showCraftingQaMenu(player);
        return SCRIPT_CONTINUE;
    }

    public void revokeGroundProfessionSkills(obj_id player) throws InterruptedException
    {
        String[] skills = getSkillListingForPlayer(player);
        int attempts = skills == null ? 0 : skills.length;
        while (skills != null && skills.length > 0 && attempts-- > 0)
        {
            for (String skillName : skills)
            {
                if (!skillName.startsWith("species_") && !skillName.startsWith("social_language_") &&
                    !skillName.startsWith("utility_") && !skillName.startsWith("common_") &&
                    !skillName.startsWith("demo_") && !skillName.startsWith("force_title_") &&
                    !skillName.startsWith("force_sensitive_") && !skillName.startsWith("pilot_") &&
                    !skillName.startsWith("internal_expertise_") && !skillName.startsWith("class_chronicles_") &&
                    !skillName.startsWith("combat_melee_basic") && !skillName.startsWith("combat_ranged_weapon_basic"))
                {
                    skill.revokeSkillSilent(player, skillName);
                }
            }
            skills = getSkillListingForPlayer(player);
        }
        utils.fullExpertiseReset(player, false);
        skill.recalcPlayerPools(player, true);
    }

    public void showCraftingEquipmentMenu(obj_id player) throws InterruptedException
    {
        String[] options =
        {
            "Complete WOD Crafting Kit",
            "Five Resource Deeds",
            "Ultra Crafting Suit"
        };
        showList(player, "All supplies are tagged for QA cleanup and placed in the Crafting QA Supplies bag.",
            "Crafting QA Equipment", options, "handleCraftingEquipmentSelect");
    }

    public int handleCraftingEquipmentSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, 3) || !beginCraftingQaIssue(player)) return SCRIPT_CONTINUE;
        obj_id bag = getCraftingQaBag(player, true);
        if (!isIdValid(bag)) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        int created = 0;
        if (idx == 0)
        {
            String[] templates =
            {
                "object/tangible/crafting/station/generic_tool.iff",
                "object/tangible/crafting/station/clothing_tool.iff",
                "object/tangible/crafting/station/structure_tool.iff",
                "object/tangible/crafting/station/clothing_station.iff",
                "object/tangible/crafting/station/structure_station.iff"
            };
            for (String template : templates) if (isIdValid(createQaObject(template, bag))) created++;
            if (isIdValid(createQaStaticItem("item_god_craftingsuit_06_01", bag))) created++;
            for (int i = 0; i < 5; i++)
            {
                if (isIdValid(createQaObject("object/tangible/veteran_reward/resource.iff", bag))) created++;
            }
        }
        else if (idx == 1)
        {
            for (int i = 0; i < 5; i++)
            {
                if (isIdValid(createQaObject("object/tangible/veteran_reward/resource.iff", bag))) created++;
            }
        }
        else if (isIdValid(createQaStaticItem("item_god_craftingsuit_06_01", bag))) created++;
        logCraftingQa(player, "Issued equipment option " + idx + " created=" + created);
        sendSystemMessageTestingOnly(player, "Created " + created + " Crafting QA supply items.");
        showCraftingEquipmentMenu(player);
        return SCRIPT_CONTINUE;
    }

    public void showBestResourceCategories(obj_id player) throws InterruptedException
    {
        showList(player, "Each selection creates one 100,000-unit crate from the best available resource in that class.",
            "Crafting QA Resources", RESOURCE_CATEGORIES, "handleBestResourceCategory");
    }

    public int handleBestResourceCategory(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, RESOURCE_BASE_TYPES.length)) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        String[] classes = getResourceChildClasses(RESOURCE_BASE_TYPES[idx]);
        if (classes == null || classes.length == 0) classes = new String[] { RESOURCE_BASE_TYPES[idx] };
        utils.setBatchScriptVar(player, SCRIPT_VAR + ".resourceClasses", classes);
        showList(player, "Select a resource class. Descendant resource types are included automatically.",
            RESOURCE_CATEGORIES[idx], classes, "handleBestResourceSelect");
        return SCRIPT_CONTINUE;
    }

    public int handleBestResourceSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        String[] classes = utils.getStringBatchScriptVar(player, SCRIPT_VAR + ".resourceClasses");
        if (classes == null || !validCraftingSelection(player, params, classes.length) || !beginCraftingQaIssue(player)) return SCRIPT_CONTINUE;
        String resourceClass = classes[sui.getListboxSelectedRow(params)];
        obj_id[] resourceTypes = craftinglib.getAllResourceChildren(resourceClass);
        obj_id best = resourceTypes == null || resourceTypes.length == 0 ? null : craftinglib.findBestResourceByAverage(resourceTypes);
        obj_id crate = isIdValid(best)
            ? createResourceCrate(best, CRAFTING_QA_RESOURCE_AMOUNT, utils.getInventoryContainer(player))
            : null;
        if (isIdValid(crate))
        {
            setObjVar(crate, CRAFTING_QA_ITEM_OBJVAR, 1);
            logCraftingQa(player, "Issued resource class " + resourceClass + " amount=" + CRAFTING_QA_RESOURCE_AMOUNT);
            sendSystemMessageTestingOnly(player, "Issued 100,000 units of the best available " + resourceClass + ".");
        }
        else
        {
            logCraftingQa(player, "FAILED resource class " + resourceClass);
            sendSystemMessageTestingOnly(player, "Unable to create a resource crate for " + resourceClass + ".");
        }
        showBestResourceCategories(player);
        return SCRIPT_CONTINUE;
    }

    public void showWodSchematicCategories(obj_id player) throws InterruptedException
    {
        String[] options =
        {
            "Potted Trees", "Nightsister Clothing", "Singing Mountain Clothing",
            "Structures and Decorations", "Boss Rewards", "Additional WOD Schematics"
        };
        showList(player, "These are one-use schematic items. Finished products are never generated.",
            "WOD Crafting Schematics", options, "handleWodSchematicCategory");
    }

    public int handleWodSchematicCategory(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, 6)) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        String[] items = getWodCraftingSchematics(idx);
        utils.setScriptVar(player, SCRIPT_VAR + ".craftingSchematicCategory", idx);
        showList(player, "Select one schematic to place in the Crafting QA Supplies bag.",
            "WOD Schematics", getRewardDisplayItems(items), "handleWodSchematicSelect");
        return SCRIPT_CONTINUE;
    }

    public int handleWodSchematicSelect(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        int category = utils.getIntScriptVar(player, SCRIPT_VAR + ".craftingSchematicCategory");
        String[] items = getWodCraftingSchematics(category);
        if (!validCraftingSelection(player, params, items.length) || !beginCraftingQaIssue(player)) return SCRIPT_CONTINUE;
        String itemName = items[sui.getListboxSelectedRow(params)];
        obj_id bag = getCraftingQaBag(player, true);
        obj_id item = isIdValid(bag) ? createQaStaticItem(itemName, bag) : null;
        if (isIdValid(item))
        {
            logCraftingQa(player, "Issued WOD schematic " + itemName);
            sendSystemMessageTestingOnly(player, "Issued " + itemName + " to the Crafting QA Supplies bag.");
        }
        else
        {
            logCraftingQa(player, "FAILED WOD schematic " + itemName);
            sendSystemMessageTestingOnly(player, "FAILED to issue " + itemName + ".");
        }
        showWodSchematicCategories(player);
        return SCRIPT_CONTINUE;
    }

    public String[] getWodCraftingSchematics(int category)
    {
        if (category == 0) return TREE_SCHEMATICS;
        if (category == 1) return NS_CLOTHING_SCHEMATICS;
        if (category == 2) return SMC_CLOTHING_SCHEMATICS;
        if (category == 3) return WOD_STRUCTURE_SCHEMATICS;
        if (category == 4) return BOSS_REWARDS;
        return WOD_OTHER_SCHEMATICS;
    }

    public void showCraftingQaStatus(obj_id player) throws InterruptedException
    {
        String[] repairQuests =
        {
            "wod_ns_repair_alter_01", "wod_ns_repair_alter_02", "wod_ns_repair_alter_03", "wod_ns_repair_alter_04",
            "wod_sm_repair_alter_01", "wod_sm_repair_alter_02", "wod_sm_repair_alter_03", "wod_sm_repair_alter_04"
        };
        String prompt = "Skill template: " + getSkillTemplate(player) + "\n" +
            "Domestic phase 4: " + yesNo(hasSkill(player, "class_domestics_phase4_novice")) + "\n" +
            "Structures phase 4: " + yesNo(hasSkill(player, "class_structures_phase4_novice")) + "\n" +
            "Entertainer phase 4: " + yesNo(hasSkill(player, "class_entertainer_phase4_novice")) + "\n\n";
        for (String quest : repairQuests) prompt += questStatus(player, quest) + " " + quest + "\n";
        prompt += "\nLearned altar schematics:";
        for (int i = 1; i <= 4; i++)
        {
            prompt += "\nAltar " + i + ": " + yesNo(hasSchematic(player, "object/draft_schematic/item/theme_park/wod_crafting_alter_" + i + ".iff"));
        }
        sui.msgbox(getSelf(), player, prompt, sui.OK_ONLY, "Crafting QA Status", "handleReturnToCraftingQa");
    }

    public int handleReturnToCraftingQa(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (canUseCraftingQa(player)) showCraftingQaMenu(player);
        return SCRIPT_CONTINUE;
    }

    public void showCraftingQaWarps(obj_id player) throws InterruptedException
    {
        String[] options =
        {
            "Nightsister Sage and Rancor Tamer",
            "Singing Mountain Sage and Rancor Tamer",
            "Altar 1 (-1150, 1281)", "Altar 2 (1455, 1387)",
            "Altar 3 (-6703, 3087)", "Altar 4 (2774, 6466)"
        };
        showList(player, "Warps do not grant or advance quests.", "WOD Crafting Warps", options, "handleCraftingQaWarp");
    }

    public int handleCraftingQaWarp(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (!validCraftingSelection(player, params, 6)) return SCRIPT_CONTINUE;
        int idx = sui.getListboxSelectedRow(params);
        float[] x = { -4002, 156, -1150, 1455, -6703, 2774 };
        float[] y = { 0, 430, 128, 135, 125, 15 };
        float[] z = { -58, 4527, 1281, 1387, 3087, 6466 };
        warpPlayer(player, "dathomir", x[idx], y[idx], z[idx], null, 0, 0, 0, "", false);
        logCraftingQa(player, "Warped to WOD crafting destination " + idx);
        return SCRIPT_CONTINUE;
    }

    public void showAltarRequirements(obj_id player) throws InterruptedException
    {
        String prompt = "Craft each key normally after the altar teaches its schematic. The production altar checks rounded crafting-component values:\n\n" +
            "Altar 1: 3 / 3 / 6\n" +
            "Altar 2: 3 / 3 / 3 / 3\n" +
            "Altar 3: 3 / 6 / 3\n" +
            "Altar 4: 6 / 2 / 2 / 2\n\n" +
            "The frog does not create keys or send repair signals.";
        sui.msgbox(getSelf(), player, prompt, sui.OK_ONLY, "WOD Altar Requirements", "handleReturnToCraftingQa");
    }

    public void confirmCraftingQaCleanup(obj_id player) throws InterruptedException
    {
        sui.msgbox(getSelf(), player,
            "Delete all frog-issued objects still tagged as Crafting QA supplies?\n\nCrafted products, learned schematics, resources already consumed, quests, and ordinary items are preserved.",
            sui.YES_NO, "Confirm Crafting QA Cleanup", "handleConfirmCraftingQaCleanup");
    }

    public int handleConfirmCraftingQaCleanup(obj_id self, dictionary params) throws InterruptedException
    {
        obj_id player = sui.getPlayerId(params);
        if (sui.getIntButtonPressed(params) == sui.BP_OK && canUseCraftingQa(player))
        {
            obj_id inventory = utils.getInventoryContainer(player);
            int removed = isIdValid(inventory) ? destroyTaggedQaItems(inventory) : 0;
            removeIfPresent(player, CRAFTING_QA_BAG_OBJVAR);
            logCraftingQa(player, "Cleaned up QA supplies removed=" + removed);
            sendSystemMessageTestingOnly(player, "Removed " + removed + " Crafting QA supply objects.");
        }
        showCraftingQaMenu(player);
        return SCRIPT_CONTINUE;
    }

    public int destroyTaggedQaItems(obj_id container) throws InterruptedException
    {
        int removed = 0;
        obj_id[] contents = getContents(container);
        if (contents == null) return 0;
        for (obj_id item : contents)
        {
            if (!isIdValid(item) || !exists(item)) continue;
            if (hasObjVar(item, CRAFTING_QA_ITEM_OBJVAR) || hasObjVar(item, CRAFTING_QA_BAG_OBJVAR))
            {
                destroyObject(item);
                removed++;
            }
            else
            {
                removed += destroyTaggedQaItems(item);
            }
        }
        return removed;
    }

    public obj_id getCraftingQaBag(obj_id player, boolean create) throws InterruptedException
    {
        if (hasObjVar(player, CRAFTING_QA_BAG_OBJVAR))
        {
            obj_id bag = getObjIdObjVar(player, CRAFTING_QA_BAG_OBJVAR);
            if (isIdValid(bag) && exists(bag)) return bag;
            removeObjVar(player, CRAFTING_QA_BAG_OBJVAR);
        }
        if (!create) return null;
        obj_id bag = createObjectInInventoryAllowOverload("object/tangible/test/qabag.iff", player);
        if (isIdValid(bag))
        {
            setName(bag, "Crafting QA Supplies - contents may be deleted");
            setObjVar(bag, CRAFTING_QA_BAG_OBJVAR, 1);
            setObjVar(bag, CRAFTING_QA_ITEM_OBJVAR, 1);
            setObjVar(player, CRAFTING_QA_BAG_OBJVAR, bag);
        }
        else sendSystemMessageTestingOnly(player, "Unable to create the Crafting QA Supplies bag. Make room in inventory.");
        return bag;
    }

    public obj_id createQaObject(String template, obj_id destination) throws InterruptedException
    {
        obj_id item = createObject(template, destination, "");
        if (isIdValid(item)) setObjVar(item, CRAFTING_QA_ITEM_OBJVAR, 1);
        return item;
    }

    public obj_id createQaStaticItem(String itemName, obj_id destination) throws InterruptedException
    {
        obj_id item = static_item.createNewItemFunction(itemName, destination);
        if (isIdValid(item)) setObjVar(item, CRAFTING_QA_ITEM_OBJVAR, 1);
        return item;
    }

    public boolean beginCraftingQaIssue(obj_id player) throws InterruptedException
    {
        int now = getGameTime();
        if (utils.hasScriptVar(player, CRAFTING_QA_COOLDOWN) && now - utils.getIntScriptVar(player, CRAFTING_QA_COOLDOWN) < 2)
        {
            sendSystemMessageTestingOnly(player, "Please wait a moment before issuing another QA item.");
            return false;
        }
        utils.setScriptVar(player, CRAFTING_QA_COOLDOWN, now);
        return true;
    }

    public boolean validCraftingSelection(obj_id player, dictionary params, int length) throws InterruptedException
    {
        if (params == null || params.isEmpty() || !canUseCraftingQa(player)) return false;
        if (sui.getIntButtonPressed(params) == sui.BP_CANCEL) return false;
        int idx = sui.getListboxSelectedRow(params);
        return idx >= 0 && idx < length;
    }

    public void logCraftingQa(obj_id player, String action) throws InterruptedException
    {
        CustomerServiceLog("craftingQaFrog", "User: (" + player + ") " + getName(player) + " - " + action);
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

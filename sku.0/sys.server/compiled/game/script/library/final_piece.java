package script.library;

import script.dictionary;
import script.location;
import script.obj_id;

public class final_piece extends script.base_script
{
    public static final String MARKER = "chronicles.finalPiece";
    private static final String TITLE = "The Final Piece";
    private static final String HAN = "relic_comm_han_solo";
    private static final String FETT = "relic_comm_boba_fett";

    // Relic, task title, then message or objective text in play order.
    private static final String[][] PHASES = {
        {HAN, "A Message from Han Solo", "Hey, kid. Looking for that last piece? An old Sabacc buddy saw a Womp Rat swallow it on Tatooine. Don't ask me about the odds. Good luck!"},
        {"relic_destroy_loot_womprat_social", "Collect Loot from any Womp Rat", "Search a Womp Rat for the missing piece."},
        {HAN, "A Message from Han Solo", "Sorry, kid. My friend's Bocce is pretty rusty. Seems he meant a Nuna on Naboo."},
        {"relic_destroy_loot_nuna", "Collect Loot from any Nuna", "Search a Nuna for the missing piece."},
        {HAN, "A Message from Han Solo", "All right, maybe he said a Corellian Durni?"},
        {"relic_comm_chewbacca", "A Message from Chewbacca", "Ar-rar-rar-rar-rar!"},
        {FETT, "A Message from Boba Fett", "Thanks for keeping Solo on the comm. One more transmission and I'll have his location."},
        {"relic_destroy_loot_durni", "Collect Loot from Durni", "Search a Durni for the missing piece."},
        {HAN, "A Message from Han Solo", "Guess who had the piece all along? My Sabacc buddy. I got it back, but I'm expecting a visitor I'd rather avoid. Look for an old smuggler's drop on Lok."},
        {"relic_goto_lok_great_maze_lok", "The Great Maze of Lok", "Find the smuggler's drop at the center of the Great Maze of Lok."},
        {HAN, "A Message from Han Solo", "Nice work, kid! Finish the collection and she'll serve you well."},
        {FETT, "A Message from Boba Fett", "Solo isn't even in this system! He's slipped away again."}
    };

    // The developer Chronicle uses ordinary relics, without charging the recipient as an author.
    public static obj_id create(obj_id inventory) throws InterruptedException
    {
        obj_id quest = createObjectOverloaded(pgc_quests.PGC_QUEST_HOLOCRON_TEMPLATE, inventory);
        if (!isIdValid(quest))
        {
            return null;
        }
        if (!initialize(quest))
        {
            destroyObject(quest);
            return null;
        }
        return quest;
    }

    private static boolean initialize(obj_id quest) throws InterruptedException
    {
        setName(quest, TITLE);
        if (!setPlayerQuestTitle(quest, TITLE) || !setPlayerQuestDescription(quest, "A quest created by the SWG Development Team using Chronicles. Find the last piece of the Star Wars Galaxies seventh anniversary collection."))
        {
            return false;
        }
        setPlayerQuestDifficulty(quest, 30);
        setObjVar(quest, MARKER, true);
        setObjVar(quest, pgc_quests.PCG_QUEST_CREATOR_NAME_OBJVAR, "SWG Development Team");
        setObjVar(quest, pgc_quests.PCG_QUEST_VERSION_OBJVAR, pgc_quests.CHRONICLE_HOLOCRON_VERSION);
        setObjVar(quest, pgc_quests.PCG_QUEST_LEVEL_OBJVAR, 30);
        setObjVar(quest, pgc_quests.PCG_QUEST_DIFFICULTY_OBJVAR, "solo");
        setObjVar(quest, pgc_quests.PCG_QUEST_INVOLVES_COMBAT_OBJVAR, true);
        setObjVar(quest, pgc_quests.PCG_QUEST_CUR_QUEST_PHASE_OBJVAR, 0);

        for (int index = 0; index < PHASES.length; index++)
        {
            String[] phase = PHASES[index];
            if (!task(quest, index, phase[0], phase[1], phase[2]))
            {
                return false;
            }
        }
        setObjVar(quest, pgc_quests.PCG_QUEST_NUM_TASKS_OBJVAR, PHASES.length);
        pgc_quests.initializeQuestTasksStatus(quest, PHASES.length);
        obj_id piece = static_item.createNewItemFunction("item_collection_seven_years_07", quest);
        if (!isIdValid(piece))
        {
            return false;
        }
        setPlayerQuestRewardData(quest, piece + "~0~0~0~0");
        attachScript(quest, pgc_quests.PGC_QUEST_HOLOCRON_SCRIPT);
        return true;
    }

    private static boolean task(obj_id quest, int index, String relic, String title, String description) throws InterruptedException
    {
        String[] info = getCollectionSlotInfo(relic);
        if (info == null || info.length <= COLLECTION_INFO_INDEX_COLLECTION)
        {
            return false;
        }
        String type = info[COLLECTION_INFO_INDEX_COLLECTION];
        String base = pgc_quests.getPgcBaseObjVar(pgc_quests.getPhaseObjVarString(index), pgc_quests.getTaskObjVarString(0)) + ".";
        setObjVar(quest, base + "task_index", index);
        setObjVar(quest, base + "task_type", type);
        setObjVar(quest, base + "task_relic", relic);
        location waypoint = null;
        int count = -1;
        if (pgc_quests.SAGA_DESTROY_MULTIPLE_LOOT.equals(type))
        {
            count = 1;
            setObjVar(quest, base + "count", count);
            setObjVar(quest, base + "message", title + " 1/1");
            setObjVar(quest, base + "drop_rate", 10);
        }
        else if (pgc_quests.SAGA_COMM_MESSAGE.equals(type))
        {
            setObjVar(quest, base + "message", description);
        }
        else if (pgc_quests.SAGA_GOTO_LOCATION.equals(type))
        {
            dictionary data = pgc_quests.getWaypointRelicData("waypoint", getCollectionSlotCategoryInfo(relic));
            if (data == null || (waypoint = data.getLocation("waypointLoc")) == null)
            {
                return false;
            }
        }
        else
        {
            return false;
        }
        if (!addPlayerQuestTask(quest, title, description, count, waypoint))
        {
            return false;
        }
        addPlayerQuestTaskRecipeData(quest, relic);
        return true;
    }
}

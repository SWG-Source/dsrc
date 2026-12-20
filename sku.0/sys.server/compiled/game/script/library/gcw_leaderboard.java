package script.library;

import script.dictionary;
import script.obj_id;
import script.obj_var_list;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

// GCW Leaderboard (GU17.6). The galaxy's boards live on the Tatooine planet object, which runs
// systems.gcw.gcw_leaderboard_master. A period is one week ending Thursday 19:00:00 GMT; period 1
// started Thursday 2 September 2010 19:00:00 GMT and its winners were set on 9 September 2010.
public class gcw_leaderboard extends script.base_script
{
    public gcw_leaderboard()
    {
    }
    public static final String MASTER_SCRIPT = "systems.gcw.gcw_leaderboard_master";
    public static final int TRACKING_START = 1283454000; // Thu 2 Sep 2010 19:00:00 GMT (GU17.6 notes)
    public static final int PERIOD_LENGTH = 7 * 24 * 60 * 60; // weekly, Thursday 19:00:00 GMT to Thursday 19:00:00 GMT
    public static final int BOARD_PLAYER_IMPERIAL = 0;
    public static final int BOARD_PLAYER_REBEL = 1;
    public static final int BOARD_GUILD_IMPERIAL = 2;
    public static final int BOARD_GUILD_REBEL = 3;
    public static final int BOARD_CITY_IMPERIAL = 4;
    public static final int BOARD_CITY_REBEL = 5;
    public static final int BOARD_COUNT = 6;
    public static final int SLOT_CURRENT = 0;
    public static final int SLOT_PREVIOUS = 1;
    public static final int SLOT_TWO_WEEKS_AGO = 2;
    public static final String OBJVAR_ROOT = "gcw_leaderboard";
    public static final String OBJVAR_PERIOD = OBJVAR_ROOT + ".period";
    public static final String[] SLOT_NAMES =
    {
        "cur",
        "prev1",
        "prev2"
    };
    public static final String HANDLER_PERIOD_END = "handleGcwLeaderboardPeriodEnd";
    public static final String HANDLER_INIT = "handleGcwLeaderboardInit";
    public static obj_id getMaster() throws InterruptedException
    {
        return getPlanetByName("tatooine");
    }
    // 0 before tracking began; otherwise the 1-based index of the week containing the time
    public static int getPeriodForTime(int time) throws InterruptedException
    {
        if (time < TRACKING_START)
        {
            return 0;
        }
        return ((time - TRACKING_START) / PERIOD_LENGTH) + 1;
    }
    public static int getCurrentPeriod() throws InterruptedException
    {
        return getPeriodForTime(getCalendarTime());
    }
    public static int getPeriodEndTime(int period) throws InterruptedException
    {
        return TRACKING_START + (period * PERIOD_LENGTH);
    }
    public static boolean isPlayerBoard(int board) throws InterruptedException
    {
        return board == BOARD_PLAYER_IMPERIAL || board == BOARD_PLAYER_REBEL;
    }
    public static boolean isGuildBoard(int board) throws InterruptedException
    {
        return board == BOARD_GUILD_IMPERIAL || board == BOARD_GUILD_REBEL;
    }
    public static boolean isImperialBoard(int board) throws InterruptedException
    {
        return (board % 2) == 0;
    }
    public static String boardVar(int slot, int board, String field) throws InterruptedException
    {
        return OBJVAR_ROOT + "." + SLOT_NAMES[slot] + "." + board + "." + field;
    }
    public static String slotEndVar(int slot) throws InterruptedException
    {
        return OBJVAR_ROOT + "." + SLOT_NAMES[slot] + ".end";
    }
    // Each entry is stored as its own objvars: <board>.s.<id> = {score, entry order} and
    // <board>.n.<id> = name. The engine limits one objvar value to 1000 bytes, so a board cannot be
    // kept as whole arrays once it has more than a few dozen entries.
    public static final int MAX_NAME_LENGTH = 100;
    public static String entryScoreVar(int slot, int board, String id) throws InterruptedException
    {
        return boardVar(slot, board, "s." + id);
    }
    public static String entryNameVar(int slot, int board, String id) throws InterruptedException
    {
        return boardVar(slot, board, "n." + id);
    }
    // Entry ids in entry order.
    public static String[] getIds(obj_id master, int slot, int board) throws InterruptedException
    {
        obj_var_list list = getObjVarList(master, boardVar(slot, board, "s"));
        if (list == null || list.getNumItems() == 0)
        {
            return new String[0];
        }
        int count = list.getNumItems();
        String[] ids = new String[count];
        int[] seq = new int[count];
        for (int i = 0; i < count; ++i)
        {
            ids[i] = list.getObjVar(i).getName();
            int[] entry = getIntArrayObjVar(master, entryScoreVar(slot, board, ids[i]));
            seq[i] = (entry == null || entry.length < 2) ? Integer.MAX_VALUE : entry[1];
        }
        Integer[] order = new Integer[count];
        for (int i = 0; i < count; ++i)
        {
            order[i] = i;
        }
        Arrays.sort(order, Comparator.comparingInt((Integer i) -> seq[i]));
        String[] result = new String[count];
        for (int i = 0; i < count; ++i)
        {
            result[i] = ids[order[i]];
        }
        return result;
    }
    public static String[] getNames(obj_id master, int slot, int board, String[] ids) throws InterruptedException
    {
        String[] names = new String[ids.length];
        for (int i = 0; i < ids.length; ++i)
        {
            String name = getStringObjVar(master, entryNameVar(slot, board, ids[i]));
            names[i] = name == null ? ids[i] : name;
        }
        return names;
    }
    public static int[] getScores(obj_id master, int slot, int board, String[] ids) throws InterruptedException
    {
        int[] scores = new int[ids.length];
        for (int i = 0; i < ids.length; ++i)
        {
            int[] entry = getIntArrayObjVar(master, entryScoreVar(slot, board, ids[i]));
            scores[i] = (entry == null || entry.length < 1) ? 0 : entry[0];
        }
        return scores;
    }
    public static boolean setEntry(obj_id master, int slot, int board, String id, String name, int score, int seq) throws InterruptedException
    {
        if (name == null || name.length() == 0)
        {
            name = id;
        }
        if (name.length() > MAX_NAME_LENGTH)
        {
            name = name.substring(0, MAX_NAME_LENGTH);
        }
        boolean ok = setObjVar(master, entryScoreVar(slot, board, id), new int[]{score, seq});
        ok &= setObjVar(master, entryNameVar(slot, board, id), name);
        if (!ok)
        {
            CustomerServiceLog("gcw_leaderboard", "Could not store entry " + id + " on board " + board + " slot " + SLOT_NAMES[slot]);
        }
        return ok;
    }
    public static void setBoard(obj_id master, int slot, int board, String[] ids, String[] names, int[] scores) throws InterruptedException
    {
        clearBoard(master, slot, board);
        if (ids == null || names == null || scores == null || ids.length != names.length || ids.length != scores.length)
        {
            return;
        }
        for (int i = 0; i < ids.length; ++i)
        {
            setEntry(master, slot, board, ids[i], names[i], scores[i], i);
        }
        setObjVar(master, boardVar(slot, board, "next"), ids.length);
    }
    public static void clearBoard(obj_id master, int slot, int board) throws InterruptedException
    {
        removeObjVar(master, OBJVAR_ROOT + "." + SLOT_NAMES[slot] + "." + board);
    }
    // Entry order: highest score first; equal scores keep their earlier position.
    public static int[] getRankOrder(int[] scores) throws InterruptedException
    {
        Integer[] order = new Integer[scores.length];
        for (int i = 0; i < order.length; ++i)
        {
            order[i] = i;
        }
        Arrays.sort(order, Comparator.comparingInt((Integer i) -> -scores[i]));
        int[] result = new int[order.length];
        for (int i = 0; i < order.length; ++i)
        {
            result[i] = order[i];
        }
        return result;
    }
    // Ends every period that has passed since the boards were last tracked. The data of the period
    // that ended becomes "Previous Week" and the old "Previous Week" becomes "2 Weeks Ago"; the
    // current list and its scores are reset. Returns null when no period ended; otherwise the
    // ended period ("period") and each board's final standings ("ids<b>", "names<b>", "scores<b>").
    public static dictionary closeEndedPeriods(obj_id master) throws InterruptedException
    {
        int now = getCurrentPeriod();
        if (now < 1)
        {
            return null;
        }
        int tracked = getIntObjVar(master, OBJVAR_PERIOD);
        if (tracked < 1)
        {
            setObjVar(master, OBJVAR_PERIOD, now);
            return null;
        }
        if (tracked >= now)
        {
            return null;
        }
        int gap = now - tracked;
        dictionary result = new dictionary();
        result.put("period", tracked);
        for (int board = 0; board < BOARD_COUNT; ++board)
        {
            if (gap == 1)
            {
                copyBoard(master, SLOT_PREVIOUS, SLOT_TWO_WEEKS_AGO, board);
            }
            else
            {
                clearBoard(master, SLOT_TWO_WEEKS_AGO, board);
            }
            String[] ids = getIds(master, SLOT_CURRENT, board);
            String[] names = getNames(master, SLOT_CURRENT, board, ids);
            int[] scores = getScores(master, SLOT_CURRENT, board, ids);
            int[] order = getRankOrder(scores);
            String[] sortedIds = new String[order.length];
            String[] sortedNames = new String[order.length];
            int[] sortedScores = new int[order.length];
            for (int i = 0; i < order.length; ++i)
            {
                sortedIds[i] = ids[order[i]];
                sortedNames[i] = names[order[i]];
                sortedScores[i] = scores[order[i]];
            }
            result.put("ids" + board, sortedIds);
            result.put("names" + board, sortedNames);
            result.put("scores" + board, sortedScores);
            int ended = gap == 1 ? SLOT_PREVIOUS : SLOT_TWO_WEEKS_AGO;
            if (gap > 2)
            {
                clearBoard(master, SLOT_TWO_WEEKS_AGO, board);
            }
            else
            {
                setBoard(master, ended, board, sortedIds, sortedNames, sortedScores);
            }
            if (gap > 1)
            {
                clearBoard(master, SLOT_PREVIOUS, board);
            }
            clearBoard(master, SLOT_CURRENT, board);
        }
        setObjVar(master, slotEndVar(SLOT_PREVIOUS), getPeriodEndTime(now - 1));
        setObjVar(master, slotEndVar(SLOT_TWO_WEEKS_AGO), getPeriodEndTime(now - 2));
        setObjVar(master, OBJVAR_PERIOD, now);
        CustomerServiceLog("gcw_leaderboard", "Closed GCW leaderboard period " + tracked + "; current period is now " + now);
        return result;
    }
    public static void copyBoard(obj_id master, int fromSlot, int toSlot, int board) throws InterruptedException
    {
        String[] ids = getIds(master, fromSlot, board);
        setBoard(master, toSlot, board, ids, getNames(master, fromSlot, board, ids), getScores(master, fromSlot, board, ids));
    }
}

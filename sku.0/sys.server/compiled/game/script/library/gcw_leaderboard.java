package script.library;

import script.dictionary;
import script.obj_id;
import script.obj_var_list;
import script.prose_package;
import script.string_id;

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
    public static final String HANDLER_SCORE = "handleGcwLeaderboardScore";
    public static final String HANDLER_REQUEST = "handleGcwLeaderboardRequest";
    public static final String HANDLER_DISPLAY = "handleGcwLeaderboardDisplay";
    public static final String HANDLER_SYNC = "handleGcwLeaderboardSync";
    // SWG Wiki, GCW Leaderboard (captured 21 Mar 2011): the top 25 players and the top 10 guilds and
    // cities are shown; the Rank Value is an entry's score as a percentage of the sum of those shown.
    public static final int DISPLAY_PLAYERS = 25;
    public static final int DISPLAY_ENTITIES = 10;
    public static final int FACTION_HASH_IMPERIAL = -615855020;
    public static final int FACTION_HASH_REBEL = 370444368;
    // Implementation cadence, not a game rule: how often an online character reports the GCW points
    // and factional presence it has earned since its last report.
    public static final float SYNC_INTERVAL = 300.0f;
    public static final String PLAYER_ROOT = "gcw_leaderboard";
    public static final String PLAYER_LIFETIME_BASE = PLAYER_ROOT + ".lifetimeGcwPoints";
    public static final String PLAYER_PRESENCE_BASE = PLAYER_ROOT + ".factionalPresenceBase";
    // written by the game server each time factional presence adds to a GCW region score
    public static final String PLAYER_PRESENCE_TOTAL = PLAYER_ROOT + ".factionalPresence";
    public static final String[] COLUMN_NAMES = 
    {
        "Rank",
        "Name",
        "Rank Value"
    };
    public static final String[] COLUMN_TYPES = 
    {
        "text",
        "text",
        "text"
    };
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
    public static int getBoard(boolean imperial, int type) throws InterruptedException
    {
        return (type * 2) + (imperial ? 0 : 1);
    }
    public static int getDisplayCount(int board) throws InterruptedException
    {
        return isPlayerBoard(board) ? DISPLAY_PLAYERS : DISPLAY_ENTITIES;
    }
    public static int find(String[] ids, String id) throws InterruptedException
    {
        for (int i = 0; i < ids.length; ++i)
        {
            if (ids[i].equals(id))
            {
                return i;
            }
        }
        return -1;
    }
    public static void addScore(obj_id master, int board, String id, String name, int points) throws InterruptedException
    {
        if (points <= 0 || id == null)
        {
            return;
        }
        int[] entry = getIntArrayObjVar(master, entryScoreVar(SLOT_CURRENT, board, id));
        int seq;
        long total = points;
        if (entry != null && entry.length >= 2)
        {
            total += entry[0];
            seq = entry[1];
        }
        else
        {
            String nextVar = boardVar(SLOT_CURRENT, board, "next");
            seq = getIntObjVar(master, nextVar);
            setObjVar(master, nextVar, seq + 1);
        }
        int previous = entry == null || entry.length < 2 ? 0 : entry[0];
        int score = (int)Math.min(Integer.MAX_VALUE, total);
        if (setEntry(master, SLOT_CURRENT, board, id, name, score, seq) && score > previous)
        {
            String[] ids = getIds(master, SLOT_CURRENT, board);
            double[] scores = Arrays.stream(getScores(master, SLOT_CURRENT, board, ids)).asDoubleStream().toArray();
            int period = isPlayerBoard(board) ? 0 : getIntObjVar(master, OBJVAR_PERIOD);
            for (leaderboard_notice change : leaderboard_notice.changes(ids, scores, id, previous))
            {
                announcePosition(board, period, change);
            }
        }
    }
    // The same numeric ID can belong to a different guild or city after a restart.
    // Compare with the scored period, even when closing several weeks late.
    private static boolean canNotifyGroup(boolean guild, int id, int period) throws InterruptedException
    {
        obj_id registry = guild ? getMasterGuildObject() : getMasterCityObject();
        if (!isIdValid(registry))
            return false;
        // A new city can already have a mayor before its registry stamp arrives.
        if (!guild && cityGetCreationTime(id) >= getPeriodEndTime(period - 1))
            return false;
        return waypoint_registry.eligibleForGcw(registry, id, getPeriodEndTime(period));
    }
    private static void announcePosition(int board, int period, leaderboard_notice change) throws InterruptedException
    {
        // Personal messages with this exact prefix route to CT_gcw in the client.
        String subject = "[GCW Leaderboard] " + (isImperialBoard(board) ? "Imperial" : "Rebel");
        if (isPlayerBoard(board))
        {
            change.send(utils.stringToObjId(change.id), subject + " character", 0, 0);
            return;
        }
        int group = utils.stringToInt(change.id);
        boolean isGuild = isGuildBoard(board);
        if (!canNotifyGroup(isGuild, group, period))
            return;
        obj_id[] members = isGuild ? guildGetMemberIds(group) : cityGetCitizenIds(group);
        if (members == null)
        {
            return;
        }
        for (obj_id member : members)
        {
            if (isIdValid(member) && (!isGuild || guildGetMemberPermissions(group, member) != guild.GUILD_PERMISSIONS_NONE))
            {
                change.send(member, subject + (isGuild ? " guild" : " city"), isGuild ? group : 0, isGuild ? 0 : group);
            }
        }
    }
    public static String formatRankValue(int score, long total) throws InterruptedException
    {
        if (total <= 0)
        {
            return "0%";
        }
        // up to three decimals without trailing zeros, as in the SWG Wiki examples (5.49%, 4.575%)
        String value = new java.math.BigDecimal((score * 100.0) / total).setScale(3, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        return value + "%";
    }
    // Rows for one board: rank, name and Rank Value for the shown entries, and the Rank Value of
    // ownId (the viewing character, or the viewer's guild or city) against the same total.
    public static dictionary buildDisplay(obj_id master, int board, int slot, String ownId) throws InterruptedException
    {
        String[] ids = getIds(master, slot, board);
        String[] names = getNames(master, slot, board, ids);
        int[] scores = getScores(master, slot, board, ids);
        int[] order = getRankOrder(scores);
        int shown = Math.min(order.length, getShownCount(master, board, slot));
        long total = 0;
        for (int i = 0; i < shown; ++i)
        {
            total += scores[order[i]];
        }
        String[][] rows = new String[shown][];
        for (int i = 0; i < shown; ++i)
        {
            rows[i] = new String[]
            {
                Integer.toString(i + 1),
                names[order[i]],
                formatRankValue(scores[order[i]], total)
            };
        }
        dictionary d = new dictionary();
        d.put("board", board);
        d.put("slot", slot);
        d.put("count", shown);
        for (int i = 0; i < shown; ++i)
        {
            d.put("row" + i, rows[i]);
        }
        int own = ownId == null ? -1 : find(ids, ownId);
        d.put("own", formatRankValue(own < 0 ? 0 : scores[own], total));
        return d;
    }
    // Hotfix 19.10 (10 Mar 2011): the Previous Week and 2 Weeks Ago guild and city windows also show
    // 6th - 10th place, starting with the first period end after the update (10 Mar 2011 19:00:00 GMT);
    // earlier ended periods keep the five-place winners list.
    public static final int PLACES_6_TO_10_FIRST_PERIOD_END = 1299783600;
    public static final int ENTITY_WINNERS = 5;
    public static int getShownCount(obj_id master, int board, int slot) throws InterruptedException
    {
        if (slot != SLOT_CURRENT && !isPlayerBoard(board) && getIntObjVar(master, slotEndVar(slot)) < PLACES_6_TO_10_FIRST_PERIOD_END)
        {
            return ENTITY_WINNERS;
        }
        return getDisplayCount(board);
    }
    public static String getOwnId(obj_id player, int board) throws InterruptedException
    {
        if (isPlayerBoard(board))
        {
            return player.toString();
        }
        int id = isGuildBoard(board) ? getGuildId(player) : getCitizenOfCityId(player);
        return id > 0 ? Integer.toString(id) : null;
    }
    // Reports the GCW points and factional presence the character earned since its last report.
    // The first report only records the starting totals, so earlier GCW history is not counted.
    public static void syncPlayer(obj_id player, int faction) throws InterruptedException
    {
        if (!isIdValid(player) || !isPlayer(player))
        {
            return;
        }
        expireCurrentWinner(player);
        long lifetime = pvpGetLifetimeGcwPoints(player);
        int presence = getIntObjVar(player, PLAYER_PRESENCE_TOTAL);
        boolean hasBase = hasObjVar(player, PLAYER_LIFETIME_BASE);
        long lifetimeBase = hasBase ? utils.stringToLong(getStringObjVar(player, PLAYER_LIFETIME_BASE)) : lifetime;
        int presenceBase = hasObjVar(player, PLAYER_PRESENCE_BASE) ? getIntObjVar(player, PLAYER_PRESENCE_BASE) : presence;
        setObjVar(player, PLAYER_LIFETIME_BASE, Long.toString(lifetime));
        setObjVar(player, PLAYER_PRESENCE_BASE, presence);
        long earned = Math.max(0, lifetime - lifetimeBase) + Math.max(0, presence - presenceBase);
        int period = getCurrentPeriod();
        // membership is tracked on every report so the join period is known before it matters
        int guildId = getContributingGuild(player, faction);
        int cityId = getContributingCity(player, faction);
        if (period < 1 || (faction != FACTION_HASH_IMPERIAL && faction != FACTION_HASH_REBEL))
        {
            return;
        }
        dictionary params = new dictionary();
        params.put("player", player);
        params.put("name", getName(player));
        params.put("imperial", faction == FACTION_HASH_IMPERIAL);
        params.put("points", (int)Math.min(Integer.MAX_VALUE, earned));
        params.put("guildId", guildId);
        params.put("cityId", cityId);
        if (earned > 0)
        {
            messageTo(getMaster(), HANDLER_SCORE, params, 0, true);
        }
    }
    // GU17.6: a member adds to the guild/city score only while aligned with the guild/city's faction, and
    // only for a period that started while the character already belonged; one who joins between
    // periods starts contributing at the next period. The character remembers the guild and city it
    // last saw and the period in which it first saw them. A membership first seen during a period
    // (including the first report after this system starts) counts from the following period.
    public static final String PLAYER_GUILD = PLAYER_ROOT + ".guildId";
    public static final String PLAYER_GUILD_SINCE = PLAYER_ROOT + ".guildSincePeriod";
    public static final String PLAYER_CITY = PLAYER_ROOT + ".cityId";
    public static final String PLAYER_CITY_SINCE = PLAYER_ROOT + ".citySincePeriod";
    public static int trackMembership(obj_id player, int id, String idVar, String sinceVar) throws InterruptedException
    {
        int period = getCurrentPeriod();
        if (id <= 0)
        {
            removeObjVar(player, idVar);
            removeObjVar(player, sinceVar);
            return 0;
        }
        if (!hasObjVar(player, idVar) || getIntObjVar(player, idVar) != id)
        {
            setObjVar(player, idVar, id);
            setObjVar(player, sinceVar, period);
            return 0;
        }
        return getIntObjVar(player, sinceVar) < period ? id : 0;
    }
    public static int getContributingGuild(obj_id player, int faction) throws InterruptedException
    {
        int guildId = trackMembership(player, getGuildId(player), PLAYER_GUILD, PLAYER_GUILD_SINCE);
        if (guildId > 0 && guildGetCurrentFaction(guildId) == faction)
        {
            return guildId;
        }
        return 0;
    }
    public static int getContributingCity(obj_id player, int faction) throws InterruptedException
    {
        int cityId = trackMembership(player, getCitizenOfCityId(player), PLAYER_CITY, PLAYER_CITY_SINCE);
        if (cityId > 0 && cityGetFaction(cityId) == faction)
        {
            return cityId;
        }
        return 0;
    }
    // The master closes any ended period before calling this, so points land in the current week.
    public static void recordScore(obj_id master, dictionary params) throws InterruptedException
    {
        boolean imperial = params.getBoolean("imperial");
        int points = params.getInt("points");
        obj_id player = params.getObjId("player");
        if (!isIdValid(player) || points <= 0)
        {
            return;
        }
        addScore(master, getBoard(imperial, 0), player.toString(), params.getString("name"), points);
        int guildId = params.getInt("guildId");
        if (guildId > 0)
        {
            addScore(master, getBoard(imperial, 1), Integer.toString(guildId), guildGetName(guildId), points);
        }
        int cityId = params.getInt("cityId");
        if (cityId > 0)
        {
            addScore(master, getBoard(imperial, 2), Integer.toString(cityId), cityGetName(cityId), points);
        }
    }
    // Winners list sizes: the top 10 characters and the top 5 guilds and cities of each faction (SWG
    // Wiki capture of 21 Mar 2011; the client's collection rows count wins by place 1-10 for
    // characters and 1-5 for guilds and cities).
    public static final int PLAYER_WINNERS = 10;
    public static final String HANDLER_PLAYER_WINNER = "handleGcwLeaderboardPlayerWinner";
    public static final String PLAYER_REIGN = PLAYER_ROOT + ".winnerPeriod.";
    public static String factionName(boolean imperial) throws InterruptedException
    {
        return imperial ? "imperial" : "rebel";
    }
    // The mail percentages are relative to the winners, not the longer terminal display list.
    private static String winnerList(dictionary ended, int board, String[] names, int limit)
    {
        int[] scores = ended.getIntArray("scores" + board);
        if (scores == null || scores.length != names.length)
        {
            return null;
        }
        return leaderboard_notice.standings(names, Arrays.stream(scores).asDoubleStream().toArray(), Math.min(names.length, limit), false);
    }
    public static void sendWinnerMail(obj_id recipient, String winner, boolean imperial, int period, String standings) throws InterruptedException
    {
        if (!isIdValid(recipient) || standings == null || standings.isEmpty())
        {
            return;
        }
        prose_package pp = new prose_package();
        pp.stringId = new string_id("gcw", "gcw_leaderboard_winner_mail_" + factionName(imperial));
        pp.actor.set(winner);
        pp.target.set(standings);
        pp.other.set(leaderboard_notice.periodEnd(getPeriodEndTime(period)));
        string_id subject = new string_id("gcw", "gcw_war_terminal_leaderboard_menu");
        // Packed standings can exceed the 1000-byte persisted messageTo limit for unloaded players.
        // Resolve the current chat recipient by ID, never by the name saved on the leaderboard.
        String firstName = getPlayerName(recipient);
        if (firstName != null && recipient.equals(getPlayerIdFromFirstName(firstName)))
        {
            utils.sendMail(subject, pp, firstName, "system");
        }
        else
        {
            utils.sendMail(subject, pp, recipient, "system");
        }
    }
    // Sends each character on a faction's winners list its result.
    public static void sendPlayerWinners(dictionary ended) throws InterruptedException
    {
        int period = ended.getInt("period");
        for (int board = BOARD_PLAYER_IMPERIAL; board <= BOARD_PLAYER_REBEL; ++board)
        {
            String[] ids = ended.getStringArray("ids" + board);
            String[] names = ended.getStringArray("names" + board);
            if (ids == null || names == null)
            {
                continue;
            }
            String standings = winnerList(ended, board, names, PLAYER_WINNERS);
            for (int i = 0; i < ids.length && i < PLAYER_WINNERS; ++i)
            {
                obj_id player = obj_id.getObjId(Long.parseLong(ids[i]));
                dictionary params = new dictionary();
                params.put("imperial", isImperialBoard(board));
                params.put("place", i + 1);
                params.put("period", period);
                messageTo(player, HANDLER_PLAYER_WINNER, params, 0, true);
                sendWinnerMail(player, names[i], isImperialBoard(board), period, standings);
                CustomerServiceLog("gcw_leaderboard", "Period " + period + " " + factionName(isImperialBoard(board)) + " character winner place " + (i + 1) + ": " + ids[i]);
            }
        }
    }
    // GU17.6 titles: the "Current Winner" slot (title Reigning Alliance Hero / Reigning Imperial
    // Champion) for the latest winners list, the 1st place badge (Elite ...), and the
    // Decorated ... badges at 1, 5, 10, 15 ... wins (rows exist through 100).
    public static void awardPlayerWinner(obj_id player, dictionary params) throws InterruptedException
    {
        boolean imperial = params.getBoolean("imperial");
        int place = params.getInt("place");
        int period = params.getInt("period");
        String faction = factionName(imperial);
        // one award per faction and period, whatever order the messages arrive in
        String wonVar = PLAYER_ROOT + ".won." + faction + "." + period;
        if (hasObjVar(player, wonVar))
        {
            return;
        }
        setObjVar(player, wonVar, 1);
        if (getIntObjVar(player, PLAYER_REIGN + faction) < period)
        {
            setObjVar(player, PLAYER_REIGN + faction, period);
        }
        grantWarAccess(player, imperial, period);
        // the Current Winner slot only for the latest winners list (a late or catch-up delivery for an
        // older period still counts the win)
        String current = "gcw_leaderboard_" + faction + "_current_winner";
        if (period >= getCurrentPeriod() - 1 && !hasCompletedCollectionSlot(player, current))
        {
            modifyCollectionSlotValue(player, current, 1);
        }
        if (place == 1)
        {
            badge.grantBadge(player, "bdg_gcw_leaderboard_" + faction + "_winner_rank1");
        }
        String total = "gcw_leaderboard_" + faction + "_win_total";
        modifyCollectionSlotValue(player, total, 1);
        modifyCollectionSlotValue(player, "gcw_leaderboard_" + faction + "_win_rank" + place, 1);
        grantCountBadge(player, "bdg_gcw_leaderboard_" + faction + "_winner_", getCollectionSlotValue(player, total));
    }
    public static void grantCountBadge(obj_id player, String prefix, long count) throws InterruptedException
    {
        if (count == 1 || (count > 0 && count % 5 == 0))
        {
            String name = prefix + count + "x";
            if (getCollectionSlotInfo(name) != null)
            {
                badge.grantBadge(player, name);
            }
        }
    }
    // The Current Winner slot is removed once the character misses the next winners list.
    public static void expireCurrentWinner(obj_id player) throws InterruptedException
    {
        int latestEnded = getCurrentPeriod() - 1;
        for (int i = 0; i < 2; ++i)
        {
            String faction = factionName(i == 0);
            String current = "gcw_leaderboard_" + faction + "_current_winner";
            if (hasCompletedCollectionSlot(player, current) && getIntObjVar(player, PLAYER_REIGN + faction) < latestEnded)
            {
                modifyCollectionSlotValue(player, current, -1);
            }
        }
    }
    public static final int ENTITY_CREDIT_PLACES = 5;
    public static final String HANDLER_MEMBER_CREDIT = "handleGcwLeaderboardMemberCredit";
    // GU17.6: members and citizens of a winning guild or city are credited (Achievement counters and
    // Badges) when they belonged for the whole winning period and share its faction. Each is asked to
    // check its own membership record, so the message also waits for offline characters.
    public static void sendEntityWinners(dictionary ended) throws InterruptedException
    {
        int period = ended.getInt("period");
        for (int board = BOARD_GUILD_IMPERIAL; board <= BOARD_CITY_REBEL; ++board)
        {
            String[] ids = ended.getStringArray("ids" + board);
            String[] names = ended.getStringArray("names" + board);
            if (ids == null || names == null)
            {
                continue;
            }
            boolean guild = isGuildBoard(board);
            String standings = winnerList(ended, board, names, ENTITY_CREDIT_PLACES);
            for (int i = 0; i < ids.length && i < ENTITY_CREDIT_PLACES; ++i)
            {
                int id = Integer.parseInt(ids[i]);
                obj_id leader = guild ? guildGetLeader(id) : cityGetLeader(id);
                sendLeaderAccess(leader, isImperialBoard(board), guild, id, period);
                if (canNotifyGroup(guild, id, period))
                    sendWinnerMail(leader, guild ? names[i] : "City " + names[i], isImperialBoard(board), period, standings);
                obj_id[] members = guild ? guildGetMemberIds(id) : cityGetCitizenIds(id);
                CustomerServiceLog("gcw_leaderboard", "Period " + period + " " + factionName(isImperialBoard(board)) + (guild ? " guild " : " city ") + "winner place " + (i + 1) + ": " + id);
                if (members == null)
                {
                    continue;
                }
                for (obj_id member : members)
                {
                    if (!isIdValid(member))
                    {
                        continue;
                    }
                    dictionary params = new dictionary();
                    params.put("imperial", isImperialBoard(board));
                    params.put("guild", guild);
                    params.put("id", id);
                    params.put("place", i + 1);
                    params.put("period", period);
                    messageTo(member, HANDLER_MEMBER_CREDIT, params, 0, true);
                }
            }
        }
    }
    public static void creditMember(obj_id player, dictionary params) throws InterruptedException
    {
        boolean imperial = params.getBoolean("imperial");
        boolean guild = params.getBoolean("guild");
        int id = params.getInt("id");
        int place = params.getInt("place");
        int period = params.getInt("period");
        String idVar = guild ? PLAYER_GUILD : PLAYER_CITY;
        String sinceVar = guild ? PLAYER_GUILD_SINCE : PLAYER_CITY_SINCE;
        if (getIntObjVar(player, idVar) != id || !hasObjVar(player, sinceVar) || getIntObjVar(player, sinceVar) >= period)
        {
            return;
        }
        if (pvpGetAlignedFaction(player) != (imperial ? FACTION_HASH_IMPERIAL : FACTION_HASH_REBEL))
        {
            return;
        }
        String kind = guild ? "guild" : "city";
        String faction = factionName(imperial);
        String creditVar = PLAYER_ROOT + ".creditPeriod." + kind + "." + faction;
        if (getIntObjVar(player, creditVar) >= period)
        {
            return;
        }
        setObjVar(player, creditVar, period);
        String total = "gcw_leaderboard_" + faction + "_" + kind + "_win_total";
        modifyCollectionSlotValue(player, total, 1);
        modifyCollectionSlotValue(player, "gcw_leaderboard_" + faction + "_" + kind + "_win_rank" + place, 1);
        if (place == 1)
        {
            badge.grantBadge(player, "bdg_gcw_leaderboard_" + faction + "_" + kind + "_winner_rank1");
        }
        grantCountBadge(player, "bdg_gcw_leaderboard_" + faction + "_" + kind + "_winner_", getCollectionSlotValue(player, total));
    }
    // GU17.6 (supersedes GU16.0-086): the ImperialWarRoom / RebelWarRoom chat rooms and the Imperial /
    // Rebel War Planner title are for same-faction character winners of the past 2 weeks, and for the
    // same-faction mayor or guild leader of a city or guild that won in the past 2 weeks. A win in
    // period p therefore grants access until the end of period p + 2. The game server reads
    // these creature objvars (seconds since 1970, GMT) for the chat room and title checks.
    public static final String PLAYER_WAR_ACCESS = PLAYER_ROOT + ".warAccess.";
    public static final String HANDLER_LEADER_ACCESS = "handleGcwLeaderboardLeaderAccess";
    public static void grantWarAccess(obj_id player, boolean imperial, int period) throws InterruptedException
    {
        if (pvpGetAlignedFaction(player) != (imperial ? FACTION_HASH_IMPERIAL : FACTION_HASH_REBEL))
        {
            return;
        }
        String var = PLAYER_WAR_ACCESS + factionName(imperial);
        int until = getPeriodEndTime(period + 2);
        if (getIntObjVar(player, var) < until)
        {
            setObjVar(player, var, until);
        }
    }
    public static void sendLeaderAccess(obj_id leader, boolean imperial, boolean guild, int id, int period) throws InterruptedException
    {
        if (!isIdValid(leader))
        {
            return;
        }
        dictionary params = new dictionary();
        params.put("imperial", imperial);
        params.put("guild", guild);
        params.put("id", id);
        params.put("period", period);
        messageTo(leader, HANDLER_LEADER_ACCESS, params, 0, true);
    }
    // The leader must still lead that guild or city when the message arrives.
    public static void grantLeaderAccess(obj_id player, dictionary params) throws InterruptedException
    {
        boolean guild = params.getBoolean("guild");
        int id = params.getInt("id");
        obj_id leader = guild ? guildGetLeader(id) : cityGetLeader(id);
        // A newly founded group can reuse the winning ID before this message arrives.
        int period = params.getInt("period");
        if (!isIdValid(leader) || !leader.equals(player) || !canNotifyGroup(guild, id, period))
        {
            return;
        }
        grantWarAccess(player, params.getBoolean("imperial"), period);
    }
}

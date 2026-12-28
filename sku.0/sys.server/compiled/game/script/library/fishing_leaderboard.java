package script.library;

import script.dictionary;
import script.obj_id;
import script.prose_package;
import script.string_id;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Weekly Fishing Leaderboard (HF17.9). Every score lives on the galaxy's master fishing object.
 * An angler scores the 10 longest non-collection fish of the period. A guild or city scores the
 * 25 longest caught by its eligible members or citizens. Only someone who already belonged when
 * the period started is eligible, so a new member contributes from the next period.
 */
public class fishing_leaderboard extends script.base_script
{
    public static final int PLAYER_FISH = 10;
    public static final int GROUP_FISH = 25;
    public static final String PLAYER = "player";
    public static final String GUILD = "guild";
    public static final String CITY = "city";

    public static final String ROOT = "fishing.lb.";
    public static final String START = ROOT + "start";
    public static final String END = ROOT + "end";
    // Membership at the start of the current period. Kept apart from the scores, which reset.
    public static final String ELIGIBLE = "fishing.lb_eligible.";
    private static final String LIST = ".list";

    // The submitted catch. The angler's guild and city are read where the angler is authoritative.
    public static void addCatch(dictionary request, obj_id angler, obj_id fish) throws InterruptedException
    {
        request.put("angler", angler);
        request.put("anglerName", getPlayerFullName(angler));
        request.put("length", fishing.getFishLength(fish));
        request.put("caught", fishing.getFishCaughtTime(fish));
        request.put("guildId", getGuildId(angler));
        request.put("cityId", getCitizenOfCityId(angler));
    }

    public static boolean isTracking(obj_id master) throws InterruptedException
    {
        return hasObjVar(master, START) && hasObjVar(master, END);
    }

    public static void score(obj_id master, dictionary request) throws InterruptedException
    {
        if (!request.containsKey("angler"))
        {
            return;
        }
        int caught = request.getInt("caught");
        // A catch after the boundary closes the period now rather than waiting for the timer.
        if (hasObjVar(master, END) && caught >= getIntObjVar(master, END) && getCalendarTime() >= getIntObjVar(master, END))
        {
            update(master);
        }
        if (!isTracking(master))
        {
            return;
        }
        // A late or retried catch from an earlier period never counts toward the current one.
        if (caught < getIntObjVar(master, START) || caught >= getIntObjVar(master, END))
        {
            return;
        }
        obj_id angler = request.getObjId("angler");
        float length = request.getFloat("length");
        if (!isIdValid(angler) || length <= 0.0f)
        {
            return;
        }
        String name = request.getString("anglerName");
        setObjVar(master, ROOT + PLAYER + "." + angler + ".name", name == null ? angler.toString() : name);
        add(master, PLAYER, angler.toString(), angler, length, PLAYER_FISH);
        int guildId = request.getInt("guildId");
        if (guildId > 0 && isEligible(master, GUILD, guildId, angler))
        {
            add(master, GUILD, Integer.toString(guildId), angler, length, GROUP_FISH);
        }
        int cityId = request.getInt("cityId");
        if (cityId > 0 && isEligible(master, CITY, cityId, angler))
        {
            add(master, CITY, Integer.toString(cityId), angler, length, GROUP_FISH);
        }
    }

    // Keep the longest fish in descending order, with the angler who caught each one.
    private static void add(obj_id master, String board, String id, obj_id angler, float length, int keep) throws InterruptedException
    {
        String key = ROOT + board + "." + id;
        float[] lengths = getFloatArrayObjVar(master, key + ".len");
        obj_id[] anglers = getObjIdArrayObjVar(master, key + ".who");
        if (lengths == null || anglers == null || lengths.length != anglers.length)
        {
            lengths = new float[0];
            anglers = new obj_id[0];
            addMember(master, ROOT + board + LIST, id);
        }
        if (!board.equals(PLAYER))
        {
            // Any eligible catch earns credit toward a group win, even one outside the best 25.
            obj_id[] credited = objvar_mangle.getMangledObjIdArrayObjVar(master, key + ".credit");
            if (credited == null || !Arrays.asList(credited).contains(angler))
            {
                credited = credited == null ? new obj_id[1] : Arrays.copyOf(credited, credited.length + 1);
                credited[credited.length - 1] = angler;
                objvar_mangle.setMangledObjIdArrayObjVar(master, key + ".credit", credited);
            }
        }
        int at = 0;
        while (at < lengths.length && lengths[at] >= length)
        {
            ++at;
        }
        if (at >= keep)
        {
            return;
        }
        int size = Math.min(lengths.length + 1, keep);
        float[] newLengths = new float[size];
        obj_id[] newAnglers = new obj_id[size];
        for (int i = 0, j = 0; i < size; ++i)
        {
            if (i == at)
            {
                newLengths[i] = length;
                newAnglers[i] = angler;
            }
            else
            {
                newLengths[i] = lengths[j];
                newAnglers[i] = anglers[j++];
            }
        }
        if (!setObjVar(master, key + ".len", newLengths))
        {
            // Keep the old lengths and anglers paired for the next rank comparison.
            return;
        }
        setObjVar(master, key + ".who", newAnglers);
        float previous = total(lengths);
        if (total(newLengths) > previous)
        {
            announceChanges(master, board, id, previous);
        }
    }

    private static void announceChanges(obj_id master, String board, String id, float previous) throws InterruptedException
    {
        // Read in entry order so equal scores keep the same order as getStandings.
        String[] ids = objvar_mangle.getMangledStringArrayObjVar(master, ROOT + board + LIST);
        if (ids == null)
        {
            return;
        }
        double[] scores = new double[ids.length];
        for (int i = 0; i < ids.length; ++i)
        {
            scores[i] = getScore(master, board, ids[i]);
        }
        for (leaderboard_notice change : leaderboard_notice.changes(ids, scores, id, previous))
        {
            if (PLAYER.equals(board))
            {
                change.send(utils.stringToObjId(change.id), "[Fishing Leaderboard] You", 0, 0);
                continue;
            }
            boolean isGuild = GUILD.equals(board);
            int group = utils.stringToInt(change.id);
            obj_id registry = isGuild ? getMasterGuildObject() : getMasterCityObject();
            // Fishing and GCW share the Thursday boundary. A reused ID must not
            // send the previous group's rank to a newly founded guild or city.
            if (!isIdValid(registry) || !waypoint_registry.eligibleForGcw(registry, group, getIntObjVar(master, END))
                    || (!isGuild && cityGetCreationTime(group) >= getIntObjVar(master, START)))
            {
                continue;
            }
            obj_id[] members = isGuild ? guildGetMemberIds(group) : cityGetCitizenIds(group);
            if (members == null)
            {
                continue;
            }
            // The chat audience is the current roster, including non-contributors.
            String subject = isGuild ? "[Fishing Leaderboard] Your guild" : "[Fishing Leaderboard] Your city";
            for (obj_id member : members)
            {
                if (isIdValid(member) && (!isGuild || guildGetMemberPermissions(group, member) != guild.GUILD_PERMISSIONS_NONE))
                {
                    change.send(member, subject, isGuild ? group : 0, isGuild ? 0 : group);
                }
            }
        }
    }

    private static void addMember(obj_id master, String listName, String id) throws InterruptedException
    {
        // Rosters and participant lists can outgrow one objvar, so store them in segments.
        String[] list = objvar_mangle.getMangledStringArrayObjVar(master, listName);
        if (list != null && Arrays.asList(list).contains(id))
        {
            return;
        }
        list = list == null ? new String[1] : Arrays.copyOf(list, list.length + 1);
        list[list.length - 1] = id;
        objvar_mangle.setMangledStringArrayObjVar(master, listName, list);
    }

    public static boolean isEligible(obj_id master, String board, int id, obj_id angler) throws InterruptedException
    {
        obj_id[] members = objvar_mangle.getMangledObjIdArrayObjVar(master, ELIGIBLE + board + "." + id);
        return members != null && Arrays.asList(members).contains(angler);
    }

    // Record who belongs at the start of a period. Use the rosters because members need not be online.
    public static void snapshotEligibility(obj_id master) throws InterruptedException
    {
        removeObjVar(master, ELIGIBLE.substring(0, ELIGIBLE.length() - 1));
        int[] guilds = getAllGuildIds();
        if (guilds != null)
        {
            for (int id : guilds)
            {
                obj_id[] members = guildGetMemberIds(id);
                if (members == null)
                {
                    continue;
                }
                List<obj_id> joined = new ArrayList<>();
                for (obj_id member : members)
                {
                    // A sponsored applicant has no permissions and is not yet a member.
                    if (guildGetMemberPermissions(id, member) != guild.GUILD_PERMISSIONS_NONE)
                    {
                        joined.add(member);
                    }
                }
                if (!joined.isEmpty())
                {
                    objvar_mangle.setMangledObjIdArrayObjVar(master, ELIGIBLE + GUILD + "." + id, joined.toArray(new obj_id[0]));
                }
            }
        }
        int[] cities = getAllCityIds();
        if (cities != null)
        {
            for (int id : cities)
            {
                obj_id[] citizens = cityGetCitizenIds(id);
                if (citizens != null && citizens.length > 0)
                {
                    objvar_mangle.setMangledObjIdArrayObjVar(master, ELIGIBLE + CITY + "." + id, citizens);
                }
            }
        }
    }

    // Periods end every Thursday at 19:00 GMT. Calendar time zero was a Thursday at 00:00 GMT.
    public static final int WEEK = 7 * 86400;
    public static final int PERIOD_OFFSET = 19 * 3600;
    public static final String[] BOARDS = {PLAYER, GUILD, CITY};
    public static final String PREVIOUS = "fishing.lb_prev";

    public static int lastBoundary(int now)
    {
        int into = (now - PERIOD_OFFSET) % WEEK;
        if (into < 0)
        {
            into += WEEK;
        }
        return now - into;
    }

    /**
     * Start tracking at the first period boundary after the master exists, as the original
     * tracking began on a Thursday at 19:00 GMT and named its first winners a week later.
     * Returns the seconds until the next period boundary.
     */
    public static int update(obj_id master) throws InterruptedException
    {
        int now = getCalendarTime();
        if (!hasObjVar(master, END))
        {
            setObjVar(master, END, lastBoundary(now) + WEEK);
        }
        int end = getIntObjVar(master, END);
        if (now >= end)
        {
            if (isTracking(master))
            {
                closePeriod(master, end);
            }
            removeObjVar(master, ROOT + PLAYER);
            removeObjVar(master, ROOT + GUILD);
            removeObjVar(master, ROOT + CITY);
            // After downtime the new period starts at the latest boundary, not at the missed one.
            int start = lastBoundary(now);
            setObjVar(master, START, start);
            setObjVar(master, END, start + WEEK);
            snapshotEligibility(master);
        }
        return getIntObjVar(master, END) - now;
    }

    // Use the same ordered board and winning count as the weekly awards. Mail
    // goes to the winner or group leader, independently of member badge credit.
    private static void sendWinnerMail(String board, int end, String[] ids, String[] names, float[] scores, int winnerCount) throws InterruptedException
    {
        if (winnerCount <= 0 || winnerCount > ids.length || ids.length != names.length || ids.length != scores.length)
        {
            return;
        }
        double[] metres = new double[winnerCount];
        for (int i = 0; i < winnerCount; ++i)
        {
            metres[i] = scores[i];
        }
        String standings = leaderboard_notice.standings(names, metres, winnerCount, true);
        String periodEnd = leaderboard_notice.periodEnd(end);
        string_id subject = new string_id("fishing", "mnu_fishing_leaderboard");
        for (int i = 0; i < winnerCount; ++i)
        {
            obj_id recipient = winnerRecipient(board, ids[i], end);
            if (!isIdValid(recipient))
            {
                continue;
            }
            prose_package body = new prose_package();
            body.stringId = new string_id("fishing", "fishing_leaderboard_winner_mail");
            body.actor.set(names[i]);
            body.other.set(periodEnd);
            body.target.set(standings);

            // As for GCW, use a verified current chat name for long offline mail.
            // The name shown on the closed board is not a delivery address.
            String firstName = getPlayerName(recipient);
            if (firstName != null && recipient.equals(getPlayerIdFromFirstName(firstName)))
            {
                utils.sendMail(subject, body, firstName, "system");
            }
            else
            {
                utils.sendMail(subject, body, recipient, "system");
            }
        }
    }

    private static obj_id winnerRecipient(String board, String id, int end) throws InterruptedException
    {
        if (PLAYER.equals(board))
        {
            return utils.stringToObjId(id);
        }
        boolean isGuild = GUILD.equals(board);
        int group = utils.stringToInt(id);
        obj_id registry = isGuild ? getMasterGuildObject() : getMasterCityObject();
        // An overdue board may refer to a group ID that has since been reused.
        if (group <= 0 || !isIdValid(registry) || !waypoint_registry.eligibleForGcw(registry, group, end)
                || (!isGuild && cityGetCreationTime(group) >= end - WEEK))
        {
            return null;
        }
        return isGuild ? guildGetLeader(group) : cityGetLeader(group);
    }

    // Keep the final standings of the two previous periods. Names are fixed as they were at the end.
    private static void closePeriod(obj_id master, int end) throws InterruptedException
    {
        copyPeriod(master, PREVIOUS + "1", PREVIOUS + "2");
        removeObjVar(master, PREVIOUS + "1");
        setObjVar(master, PREVIOUS + "1.end", end);
        for (String board : BOARDS)
        {
            String[] ids = getStandings(master, board);
            if (ids.length == 0)
            {
                continue;
            }
            String[] names = new String[ids.length];
            float[] scores = new float[ids.length];
            for (int i = 0; i < ids.length; ++i)
            {
                String name = getEntryName(master, board, ids[i]);
                names[i] = name == null ? ids[i] : name;
                scores[i] = getScore(master, board, ids[i]);
            }
            savePeriod(master, PREVIOUS + "1." + board, ids, names, scores);
            int winners = winnerCount(board, scores);
            awardWinners(master, board, end, ids, scores, winners);
            sendWinnerMail(board, end, ids, names, scores, winners);
        }
    }

    private static int qualifyingPlaces(String board)
    {
        return PLAYER.equals(board) ? 5 : 3;
    }

    // Scores are in display order. Extend the last qualifying entry through
    // every equal score, without counting distinct scores as separate places.
    static int winnerCount(String board, float[] scores)
    {
        int count = Math.min(qualifyingPlaces(board), scores.length);
        while (count < scores.length && scores[count] == scores[count - 1])
        {
            ++count;
        }
        return count;
    }

    // Only the latest closed week grants travel. A request can beat the close
    // timer on Thursday or at startup. Let the registry retry an incomplete week.
    public static int[] travelWinners(obj_id master, boolean cityList, int end) throws InterruptedException
    {
        if (isTracking(master) && getIntObjVar(master, END) <= end)
        {
            return null;
        }
        if (getIntObjVar(master, PREVIOUS + "1.end") != end)
        {
            return new int[0];
        }
        String board = cityList ? CITY : GUILD;
        String key = PREVIOUS + "1." + board;
        String[] ids = objvar_mangle.getMangledStringArrayObjVar(master, key + ".ids");
        float[] scores = objvar_mangle.getMangledFloatArrayObjVar(master, key + ".scores");
        if (ids == null && scores == null && !hasObjVar(master, key))
        {
            return new int[0];
        }
        if (ids == null || scores == null || ids.length != scores.length)
        {
            return null;
        }
        int[] winners = new int[winnerCount(board, scores)];
        for (int i = 0; i < winners.length; ++i)
        {
            winners[i] = utils.stringToInt(ids[i]);
        }
        return winners;
    }

    private static void awardWinners(obj_id master, String board, int end, String[] ids, float[] scores, int winners) throws InterruptedException
    {
        int place = 1;
        for (int i = 0; i < winners; ++i)
        {
            // Ties share the first position occupied by their score, including
            // first place and any entries extending past the final rank slot.
            if (i > 0 && scores[i] != scores[i - 1])
            {
                place = i + 1;
            }
            obj_id[] recipients = PLAYER.equals(board)
                    ? new obj_id[] {utils.stringToObjId(ids[i])}
                    : objvar_mangle.getMangledObjIdArrayObjVar(master, ROOT + board + "." + ids[i] + ".credit");
            if (recipients == null)
            {
                continue;
            }
            dictionary award = new dictionary();
            award.put("board", board);
            award.put("end", end);
            award.put("galaxy", getClusterName());
            award.put("place", place);
            for (obj_id recipient : recipients)
            {
                if (isIdValid(recipient))
                {
                    messageTo(recipient, "handleFishingLeaderboardWin", award, 0, true);
                }
            }
        }
    }

    // Runs on the angler. Previously queued messages only represented first place.
    public static void creditWinner(obj_id player, dictionary award) throws InterruptedException
    {
        String board = award.getString("board");
        int end = award.getInt("end");
        int place = award.containsKey("place") ? award.getInt("place") : 1;
        if ((!PLAYER.equals(board) && !GUILD.equals(board) && !CITY.equals(board)) ||
                place < 1 || place > qualifyingPlaces(board))
        {
            return;
        }
        String once = "fishing.lb_award." + board;
        if (!getClusterName().equals(award.getString("galaxy")) || getIntObjVar(player, once) >= end)
        {
            return;
        }
        String counter = board.equals(PLAYER) ? "fishing_leaderboard_win" : "fishing_leaderboard_" + board + "_win";
        String badgeName = board.equals(PLAYER) ? "bdg_fishing_leaderboard_winner" : "bdg_fishing_leaderboard_" + board + "_winner";
        if (!modifyCollectionSlotValue(player, counter + "_total", 1))
        {
            return;
        }
        setObjVar(player, once, end);
        modifyCollectionSlotValue(player, counter + "_rank" + place, 1);
        if (place == 1 && !badge.hasBadge(player, badgeName + "_rank1"))
        {
            badge.grantBadge(player, badgeName + "_rank1");
        }
        // Appearance badges at 1, 5, 10, 15 and so on through 100.
        long total = getCollectionSlotValue(player, counter + "_total");
        if (total == 1 || (total % 5 == 0 && total <= 100))
        {
            String step = badgeName + "_" + total + "x";
            if (!badge.hasBadge(player, step))
            {
                badge.grantBadge(player, step);
            }
        }
    }

    private static void copyPeriod(obj_id master, String from, String to) throws InterruptedException
    {
        removeObjVar(master, to);
        if (!hasObjVar(master, from + ".end"))
        {
            return;
        }
        setObjVar(master, to + ".end", getIntObjVar(master, from + ".end"));
        for (String board : BOARDS)
        {
            String key = from + "." + board;
            String[] ids = objvar_mangle.getMangledStringArrayObjVar(master, key + ".ids");
            String[] names = objvar_mangle.getMangledStringArrayObjVar(master, key + ".names");
            float[] scores = objvar_mangle.getMangledFloatArrayObjVar(master, key + ".scores");
            if (ids != null && names != null && scores != null)
            {
                savePeriod(master, to + "." + board, ids, names, scores);
            }
        }
    }

    // A full week's standings can outgrow one objvar, so store them in segments.
    private static void savePeriod(obj_id master, String key, String[] ids, String[] names, float[] scores) throws InterruptedException
    {
        objvar_mangle.setMangledStringArrayObjVar(master, key + ".ids", ids);
        objvar_mangle.setMangledStringArrayObjVar(master, key + ".names", names);
        objvar_mangle.setMangledFloatArrayObjVar(master, key + ".scores", scores);
    }

    // Pole menu choices: {menu label, board, period}. Period 0 is the current week.
    public static final String[][] VIEWS = {
        {"mnu_fishing_leaderboard_player_current", PLAYER, "0"},
        {"mnu_fishing_leaderboard_player_prev1", PLAYER, "1"},
        {"mnu_fishing_leaderboard_player_prev2", PLAYER, "2"},
        {"mnu_fishing_leaderboard_guild_current", GUILD, "0"},
        {"mnu_fishing_leaderboard_guild_prev1", GUILD, "1"},
        {"mnu_fishing_leaderboard_guild_prev2", GUILD, "2"},
        {"mnu_fishing_leaderboard_city_current", CITY, "0"},
        {"mnu_fishing_leaderboard_city_prev1", CITY, "1"},
        {"mnu_fishing_leaderboard_city_prev2", CITY, "2"}
    };
    // My Guild, My City and the Historical views have strings but no sourced contents, so they are not offered.

    public static void requestView(obj_id viewer, String label, String board, int period) throws InterruptedException
    {
        fishing_records.listen(viewer);
        dictionary request = new dictionary();
        request.put("viewer", viewer);
        request.put("label", label);
        request.put("board", board);
        request.put("period", period);
        messageTo(fishing.getMasterFishingObject(), "handleReadFishingLeaderboard", request, 0, false);
    }

    // Build the rows on the master and send them to the viewer.
    public static void readView(obj_id master, dictionary request) throws InterruptedException
    {
        String board = request.getString("board");
        int period = request.getInt("period");
        dictionary view = new dictionary();
        view.put("label", request.getString("label"));
        ArrayList<String[]> rows = new ArrayList<>();
        // The final client's string table has no column labels; these are plain descriptions.
        view.put("columns", new String[] {"Rank", "Name", "Score"});
        if (period == 0)
        {
            String[] ids = getStandings(master, board);
            for (int i = 0; i < ids.length; ++i)
            {
                String name = getEntryName(master, board, ids[i]);
                rows.add(new String[] {Integer.toString(i + 1), name == null ? ids[i] : name, getScore(master, board, ids[i]) + "m"});
            }
            if (isTracking(master))
            {
                view.put("prompt", "Period ending " + getCalendarTimeStringGMT(getIntObjVar(master, END)));
            }
        }
        else
        {
            String key = PREVIOUS + period;
            String[] names = objvar_mangle.getMangledStringArrayObjVar(master, key + "." + board + ".names");
            float[] scores = objvar_mangle.getMangledFloatArrayObjVar(master, key + "." + board + ".scores");
            if (names != null && scores != null)
            {
                for (int i = 0; i < names.length && i < scores.length; ++i)
                {
                    rows.add(new String[] {Integer.toString(i + 1), names[i], scores[i] + "m"});
                }
            }
            if (hasObjVar(master, key + ".end"))
            {
                view.put("prompt", "Period ending " + getCalendarTimeStringGMT(getIntObjVar(master, key + ".end")));
            }
        }
        view.put("count", rows.size());
        for (int i = 0; i < rows.size(); ++i)
        {
            view.put("row" + i, rows.get(i));
        }
        messageTo(request.getObjId("viewer"), "handleFishingLeaderboard", view, 0, false);
    }

    public static void showView(obj_id viewer, dictionary view) throws InterruptedException
    {
        int count = view.getInt("count");
        String[] columns = view.getStringArray("columns");
        String[] types = new String[columns.length];
        Arrays.fill(types, "text");
        String[][] rows = new String[count][];
        for (int i = 0; i < count; ++i)
        {
            rows[i] = view.getStringArray("row" + i);
        }
        String prompt = view.getString("prompt");
        sui.table(viewer, viewer, sui.OK_ONLY, "@fishing:" + view.getString("label"), "noHandler",
                prompt == null ? getClusterName() : prompt, columns, types, rows, true, true);
    }

    public static float total(float[] lengths)
    {
        float sum = 0.0f;
        if (lengths != null)
        {
            for (float length : lengths)
            {
                sum += length;
            }
        }
        return sum;
    }

    public static float getScore(obj_id master, String board, String id) throws InterruptedException
    {
        return total(getFloatArrayObjVar(master, ROOT + board + "." + id + ".len"));
    }

    public static String getEntryName(obj_id master, String board, String id) throws InterruptedException
    {
        if (board.equals(PLAYER))
        {
            return getStringObjVar(master, ROOT + PLAYER + "." + id + ".name");
        }
        int number = utils.stringToInt(id);
        return board.equals(GUILD) ? guildGetName(number) : cityGetName(number);
    }

    // Ids on a board, highest score first.
    public static String[] getStandings(obj_id master, String board) throws InterruptedException
    {
        String[] ids = objvar_mangle.getMangledStringArrayObjVar(master, ROOT + board + LIST);
        if (ids == null)
        {
            return new String[0];
        }
        final float[] scores = new float[ids.length];
        Integer[] order = new Integer[ids.length];
        for (int i = 0; i < ids.length; ++i)
        {
            scores[i] = getScore(master, board, ids[i]);
            order[i] = i;
        }
        Arrays.sort(order, Comparator.comparingDouble(i -> -scores[i]));
        String[] sorted = new String[ids.length];
        for (int i = 0; i < ids.length; ++i)
        {
            sorted[i] = ids[order[i]];
        }
        return sorted;
    }
}

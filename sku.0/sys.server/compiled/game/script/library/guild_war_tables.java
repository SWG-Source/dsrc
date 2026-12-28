package script.library;

import script.dictionary;
import script.obj_id;
import script.obj_var_list;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Preserve native statistics. Add the pending offers, ending reasons and wars with zero kills. */
public final class guild_war_tables extends script.base_script
{
    private static final String NATIVE = "guildWarsEnded.";
    private static final String ADDED = "guildWarStatus.";
    private static final String RECENT_PAIR = "guildWarRecentPair.";
    private static final String SERIAL = ADDED + "revision";
    private static final int LIMIT = 100; // Same history depth as GuildInterface.
    private static final String[] ACTIVE = {"Name - Guild A", "Abbrev - Guild A", "Kill Count - Guild A",
            "Guild War PvP Enabled Count - Guild A", "Name - Guild B", "Abbrev - Guild B",
            "Kill Count - Guild B", "Guild War PvP Enabled Count - Guild B", "Last Updated"};
    private static final String[] ENDED = {"Name - Guild A", "Abbrev - Guild A", "Kill Count - Guild A",
            "Name - Guild B", "Abbrev - Guild B", "Kill Count - Guild B", "Time Ended"};

    public static int revision(obj_id master)
    {
        return getIntObjVar(master, SERIAL);
    }

    public static int nativeIndex(obj_id master)
    {
        return getIntObjVar(master, NATIVE + "mostRecentIndex");
    }

    public static String[] snapshot(int a, int b, String reason)
    {
        int first = guildGetGuildWarKillCount(a, b), second = guildGetGuildWarKillCount(b, a);
        if (first <= second)
        {
            int temp = a;
            a = b;
            b = temp;
            temp = first;
            first = second;
            second = temp;
        }
        return new String[]{guildGetName(a), guildGetAbbrev(a), String.valueOf(first),
                guildGetName(b), guildGetAbbrev(b), String.valueOf(second),
                getCalendarTimeStringLocal_YYYYMMDDHHMMSS(getCalendarTime()), reason};
    }

    public static void remember(obj_id master, int a, int b, String[] row, int previously) throws InterruptedException
    {
        // The native code stores only wars with kills and omits guilds deleted during disband.
        // If it supplied a timestamp, use that exact value to match its row, even at a second boundary.
        int current = nativeIndex(master);
        if (current != previously && current > 0 && current <= LIMIT)
        {
            String value = getStringObjVar(master, NATIVE + current);
            if (value != null)
            {
                String[] parts = value.split("~", -1);
                if (parts.length == 7 && Arrays.equals(parts, 0, 6, row, 0, 6))
                    row[6] = getCalendarTimeStringLocal_YYYYMMDDHHMMSS(utils.stringToInt(parts[6]));
            }
        }
        int next = revision(master) + 1;
        if (next <= 0 || !setObjVar(master, ADDED + (next % LIMIT), row) || !setObjVar(master, SERIAL, next))
            LOG("guildWar", "Could not persist a war status for " + row[0] + " and " + row[3]);
        else
            utils.setLocalVar(master, RECENT_PAIR + (next % LIMIT), new int[]{next, Math.min(a, b), Math.max(a, b)});
    }

    // The history counter advances for every guild. Keep an open decision valid
    // across other wars, but reject rematches and gaps after a restart or wrap.
    public static boolean sameWar(obj_id master, int a, int b, int shown) throws InterruptedException
    {
        int latest = revision(master);
        if (shown < 0 || shown > latest || latest - shown > LIMIT)
            return false;
        for (int n = latest; n > shown; --n)
        {
            int[] pair = utils.getIntArrayLocalVar(master, RECENT_PAIR + (n % LIMIT));
            if (pair == null || pair.length != 3 || pair[0] != n ||
                    (pair[1] == Math.min(a, b) && pair[2] == Math.max(a, b)))
                return false;
        }
        return true;
    }

    private static List<String[]> rows(dictionary original, int size)
    {
        List<String[]> rows = new ArrayList<>();
        if (original == null)
            return rows;
        String[][] columns = new String[size][];
        for (int i = 0; i < size; ++i)
        {
            columns[i] = original.getStringArray("column" + i);
            if (columns[i] == null || columns[i].length != columns[0].length)
                return rows;
        }
        for (int i = 0; i < columns[0].length; ++i)
        {
            String[] row = new String[size + 1];
            for (int j = 0; j < size; ++j)
                row[j] = columns[j][i];
            row[size] = "";
            rows.add(row);
        }
        return rows;
    }

    private static dictionary table(String[] headings, List<String[]> rows)
    {
        if (rows.isEmpty())
            return null;
        int width = headings.length + 1;
        String[] names = Arrays.copyOf(headings, width);
        names[width - 1] = "Status";
        String[] types = new String[width];
        Arrays.fill(types, "text");
        types[2] = "integer";
        if (headings == ACTIVE)
            types[3] = types[6] = types[7] = "integer";
        else
            types[5] = "integer";
        dictionary result = new dictionary();
        result.put("column", names);
        result.put("columnType", types);
        for (int i = 0; i < width; ++i)
        {
            String[] column = new String[rows.size()];
            for (int j = 0; j < column.length; ++j)
                column[j] = rows.get(j)[i];
            result.put("column" + i, column);
        }
        return result;
    }

    private static String pair(int a, int b)
    {
        return Math.min(a, b) + "_" + Math.max(a, b);
    }

    // Each native read copies a whole enemy array. Share it within one view only.
    private static Set<Integer> enemies(Map<Integer, Set<Integer>> cache, int id)
    {
        return cache.computeIfAbsent(id, key -> {
            int[] declared = guildGetEnemies(key);
            if (declared == null || declared.length == 0)
                return java.util.Collections.emptySet();
            Set<Integer> result = new HashSet<>();
            for (int enemy : declared)
                result.add(enemy);
            return result;
        });
    }

    // GuildInterface caches names until an enemy changes. A rename can leave the
    // old row in that snapshot, even after another guild has taken the old name.
    private static boolean currentSide(String[] row, int offset, int id, int enemy)
    {
        return row[offset + 1].equals(guildGetAbbrev(id)) &&
                row[offset + 2].equals(String.valueOf(guildGetGuildWarKillCount(id, enemy))) &&
                row[offset + 3].equals(String.valueOf(guildGetCountMembersGuildWarPvPEnabled(id)));
    }

    private static boolean stale(List<String[]> rows, int[] guilds, Map<String, String[]> scored)
    {
        // findGuild scans all guilds and also matches abbreviations. Resolve only
        // exact names from the scored rows in a single pass over current IDs.
        Map<String, Integer> ids = new HashMap<>();
        for (String[] row : rows)
        {
            ids.put(row[0], 0);
            ids.put(row[4], 0);
        }
        if (guilds == null || guilds.length == 0)
        {
            // A lone war needs only two native lookups. Reject abbreviation
            // matches before using the returned IDs for a truce.
            for (Map.Entry<String, Integer> entry : ids.entrySet())
            {
                int id = findGuild(entry.getKey());
                if (id <= 0 || !entry.getKey().equals(guildGetName(id)))
                    return true;
                entry.setValue(id);
            }
        }
        else
        {
            for (int id : guilds)
            {
                String name = guildGetName(id);
                if (ids.containsKey(name) && ids.put(name, id) != 0)
                    return true;
            }
        }
        for (String[] row : rows)
        {
            int a = ids.get(row[0]), b = ids.get(row[4]);
            if (a <= 0 || b <= 0 || !currentSide(row, 0, a, b) || !currentSide(row, 4, b, a))
                return true;
            int latest = Math.max(guildGetGuildWarKillCountUpdateTime(a, b), guildGetGuildWarKillCountUpdateTime(b, a));
            if (latest > 0 && !row[8].equals(getCalendarTimeStringLocal_YYYYMMDDHHMMSS(latest)))
                return true;
            if (scored.put(pair(a, b), row) != null)
                return true;
        }
        return false;
    }

    // Rebuild only stale snapshots, using the same mutual-war and ordering rules
    // as GuildInterface. A zero-kill war is shown only when it has a pending offer.
    private static List<String[]> currentWars(int[] guilds, Map<Integer, Set<Integer>> declarations,
            Map<String, String[]> scored)
    {
        scored.clear();
        List<int[]> wars = new ArrayList<>();
        for (int a : guilds)
        {
            for (int b : enemies(declarations, a))
            {
                if (a >= b || !guildExists(b) || !enemies(declarations, b).contains(a))
                    continue;
                int first = guildGetGuildWarKillCount(a, b), second = guildGetGuildWarKillCount(b, a);
                if (first <= 0 && second <= 0)
                    continue;
                int left = guildGetGuildWarKillCountUpdateTime(a, b), right = guildGetGuildWarKillCountUpdateTime(b, a);
                if (first > second || (first == second && left > right))
                    wars.add(new int[]{a, b, first, second, Math.max(left, right)});
                else
                    wars.add(new int[]{b, a, second, first, Math.max(left, right)});
            }
        }
        wars.sort(java.util.Comparator.<int[]>comparingInt(w -> w[4]).reversed()
                .thenComparingInt(w -> Math.min(w[0], w[1])).thenComparingInt(w -> Math.max(w[0], w[1])));
        List<String[]> rows = new ArrayList<>();
        for (int[] war : wars)
        {
            int a = war[0], b = war[1];
            String[] row = {guildGetName(a), guildGetAbbrev(a), String.valueOf(war[2]),
                    String.valueOf(guildGetCountMembersGuildWarPvPEnabled(a)), guildGetName(b), guildGetAbbrev(b),
                    String.valueOf(war[3]), String.valueOf(guildGetCountMembersGuildWarPvPEnabled(b)),
                    getCalendarTimeStringLocal_YYYYMMDDHHMMSS(war[4]), ""};
            rows.add(row);
            scored.put(pair(a, b), row);
        }
        return rows;
    }

    public static dictionary active(dictionary data) throws InterruptedException
    {
        List<String[]> rows = rows(data, ACTIVE.length);
        obj_id master = getMasterGuildObject();
        obj_var_list offers = isIdValid(master) ? guild_war_endings.offers(master) : null;
        if (offers == null || offers.getNumItems() == 0)
            return table(ACTIVE, rows);
        Map<String, String[]> scored = new HashMap<>();
        Map<Integer, Set<Integer>> declarations = new HashMap<>();
        if (!rows.isEmpty())
        {
            int[] guilds = rows.size() == 1 ? null : getAllGuildIds();
            if (stale(rows, guilds, scored))
            {
                if (rows.size() == 1)
                    guilds = getAllGuildIds();
                if (guilds == null || guilds.length == 0)
                    return table(ACTIVE, rows);
                rows = currentWars(guilds, declarations, scored);
            }
        }
        // Indexed access starts a new traversal for each obj_var_list entry.
        for (Enumeration<?> keys = offers.keys(); keys.hasMoreElements(); )
        {
            int[] offer = guild_war_endings.readOffer(master, (String) keys.nextElement());
            if (offer == null || offer.length != 3)
                continue;
            int a = offer[0], b = offer[1];
            if (!guildExists(a) || !guildExists(b) || !enemies(declarations, a).contains(b) ||
                    !enemies(declarations, b).contains(a))
                continue;
            String key = pair(a, b);
            String[] row = scored.get(key);
            String left = guildGetName(a);
            if (row == null)
            {
                row = new String[]{left, guildGetAbbrev(a), String.valueOf(guildGetGuildWarKillCount(a, b)),
                        String.valueOf(guildGetCountMembersGuildWarPvPEnabled(a)), guildGetName(b), guildGetAbbrev(b),
                        String.valueOf(guildGetGuildWarKillCount(b, a)), String.valueOf(guildGetCountMembersGuildWarPvPEnabled(b)),
                        "", ""};
                rows.add(row);
                scored.put(key, row);
            }
            row[9] = left + " offered truce";
        }
        return table(ACTIVE, rows);
    }

    private static Date localTime(SimpleDateFormat format, String text)
    {
        // libc %Z can give a whole-hour offset (+11, -03). Java's z
        // pattern expects numeric offsets to include minutes (+1100).
        if (text.length() == 23 && (text.charAt(20) == '+' || text.charAt(20) == '-'))
            text += "00";
        ParsePosition position = new ParsePosition(0);
        Date result = format.parse(text, position);
        return position.getIndex() == text.length() ? result : null;
    }

    // Each archive is already newest first. Compare the two streams by instant
    // when their local zone labels differ, e.g. 01:15 EST follows 01:45 EDT.
    private static boolean newer(String nativeTime, String statusTime, SimpleDateFormat format)
    {
        if (nativeTime.length() > 20 && statusTime.length() > 20 &&
                !nativeTime.substring(20).equals(statusTime.substring(20)))
        {
            Date nativeInstant = localTime(format, nativeTime);
            Date statusInstant = localTime(format, statusTime);
            if (nativeInstant != null && statusInstant != null)
                return nativeInstant.after(statusInstant);
        }
        return nativeTime.compareTo(statusTime) > 0;
    }

    public static dictionary ended(dictionary data)
    {
        List<String[]> nativeRows = rows(data, ENDED.length);
        List<String[]> statuses = new ArrayList<>();
        obj_id master = getMasterGuildObject();
        int latest = isIdValid(master) ? revision(master) : 0;
        for (int n = latest; n > 0 && latest - n < LIMIT; --n)
        {
            String[] row = getStringArrayObjVar(master, ADDED + (n % LIMIT));
            if (row == null || row.length != 8)
                continue;
            // Match at most one native row, preserving repeat wars with the same kill counts.
            for (int i = 0; i < nativeRows.size(); ++i)
                if (Arrays.equals(row, 0, 7, nativeRows.get(i), 0, 7))
                {
                    nativeRows.remove(i);
                    break;
                }
            statuses.add(row);
        }
        List<String[]> combined = new ArrayList<>();
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US);
        format.setLenient(false);
        int next = 0;
        for (String[] row : statuses)
        {
            while (next < nativeRows.size() && newer(nativeRows.get(next)[6], row[6], format))
                combined.add(nativeRows.get(next++));
            combined.add(row);
        }
        combined.addAll(nativeRows.subList(next, nativeRows.size()));
        return table(ENDED, combined.subList(0, Math.min(combined.size(), LIMIT)));
    }
}

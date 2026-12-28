package script.library;

import script.dictionary;
import script.obj_id;
import script.obj_var_list;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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

    public static dictionary active(dictionary data) throws InterruptedException
    {
        List<String[]> rows = rows(data, ACTIVE.length);
        obj_id master = getMasterGuildObject();
        obj_var_list offers = isIdValid(master) ? guild_war_endings.offers(master) : null;
        if (offers != null)
            for (int i = 0; i < offers.getNumItems(); ++i)
            {
                int[] offer = guild_war_endings.readOffer(master, offers.getObjVar(i).getName());
                if (offer == null || offer.length != 3)
                    continue;
                int a = offer[0], b = offer[1];
                if (!guildExists(a) || !guildExists(b) || !guild.hasDeclaredWarAgainst(a, b) ||
                        !guild.hasDeclaredWarAgainst(b, a))
                    continue;
                String left = guildGetName(a), right = guildGetName(b);
                String status = left + " offered truce";
                boolean found = false;
                for (String[] row : rows)
                    if ((left.equals(row[0]) && right.equals(row[4])) || (right.equals(row[0]) && left.equals(row[4])))
                    {
                        row[9] = status;
                        found = true;
                        break;
                    }
                if (!found)
                    rows.add(new String[]{left, guildGetAbbrev(a), String.valueOf(guildGetGuildWarKillCount(a, b)),
                        String.valueOf(guildGetCountMembersGuildWarPvPEnabled(a)), right, guildGetAbbrev(b),
                        String.valueOf(guildGetGuildWarKillCount(b, a)), String.valueOf(guildGetCountMembersGuildWarPvPEnabled(b)),
                        "", status});
            }
        return table(ACTIVE, rows);
    }

    public static dictionary ended(dictionary data)
    {
        List<String[]> nativeRows = rows(data, ENDED.length);
        List<String[]> combined = new ArrayList<>();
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
            combined.add(row);
        }
        combined.addAll(nativeRows);
        combined.sort((a,b) -> b[6].compareTo(a[6]));
        return table(ENDED, combined.subList(0, Math.min(combined.size(), LIMIT)));
    }
}

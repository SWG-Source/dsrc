package script.library;

import script.dictionary;
import script.obj_id;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** A change to a current leaderboard. The standings and the notices share the same entry-order tiebreak. */
public final class leaderboard_notice extends script.base_script
{
    public final String id;
    public final int from;
    public final int to;

    // The game script loader instantiates each library when it is loaded.
    public leaderboard_notice()
    {
        this(null, 0, 0);
    }

    private leaderboard_notice(String id, int from, int to)
    {
        this.id = id;
        this.from = from;
        this.to = to;
    }

    // Only one score can increase per submission. Count the entries still ahead, then sort just the
    // ones passed. Everyone else keeps their rank. Input is in entry order, after storing the score.
    public static List<leaderboard_notice> changes(String[] ids, double[] scores, String id, double previous)
    {
        List<leaderboard_notice> result = new ArrayList<>();
        int index = Arrays.asList(ids).indexOf(id);
        if (index < 0 || scores[index] <= previous)
        {
            return result;
        }
        List<Integer> passed = new ArrayList<>();
        int rank = 1;
        for (int i = 0; i < ids.length; ++i)
        {
            if (i == index)
            {
                continue;
            }
            if (scores[i] > scores[index] || (scores[i] == scores[index] && i < index))
            {
                ++rank;
            }
            else if (previous == 0 || scores[i] > previous || (scores[i] == previous && i < index))
            {
                passed.add(i);
            }
        }
        if (previous == 0 || !passed.isEmpty())
        {
            result.add(new leaderboard_notice(id, previous == 0 ? 0 : rank + passed.size(), rank));
            passed.sort(Comparator.comparingDouble(i -> -scores[i]));
            for (int i : passed)
            {
                result.add(new leaderboard_notice(ids[i], rank, rank + 1));
                ++rank;
            }
        }
        return result;
    }

    public String describe(String subject)
    {
        return subject + (from == 0 ? " entered at #" : " moved from #" + from + " to #") + to + ".";
    }

    // The master and the client can be on different game servers. Route to the authoritative player.
    // Unlike end-of-period mail, chat must never be queued for delivery after the player's next login.
    public void send(obj_id recipient, String subject, int guildId, int cityId) throws InterruptedException
    {
        if (isIdValid(recipient) && isPlayerConnected(recipient))
        {
            dictionary params = new dictionary();
            params.put("text", describe(subject));
            params.put("guildId", guildId);
            params.put("cityId", cityId);
            messageTo(recipient, "handleLeaderboardPosition", params, 0, false);
        }
    }

    // Check membership again at delivery in case the character left while the notice was in flight.
    public static void deliver(obj_id self, dictionary params) throws InterruptedException
    {
        int guildId = params.getInt("guildId");
        int cityId = params.getInt("cityId");
        if (!isPlayerConnected(self) ||
            (guildId > 0 && (getGuildId(self) != guildId || guildGetMemberPermissions(guildId, self) == guild.GUILD_PERMISSIONS_NONE)) ||
            (cityId > 0 && getCitizenOfCityId(self) != cityId))
        {
            return;
        }
        sendSystemMessage(self, params.getString("text"), null);
    }

    // Both original 2011 mayor mail transcriptions use Pacific time including the daylight suffix.
    private static final DateTimeFormatter PERIOD_END = DateTimeFormatter
            .ofPattern("EEE MMM d HH:mm:ss uuuu z", Locale.US).withZone(ZoneId.of("America/Los_Angeles"));

    public static String periodEnd(int seconds)
    {
        return PERIOD_END.format(Instant.ofEpochSecond(seconds));
    }

    // The last field of each winner mail is the same numbered list for every recipient on the board.
    public static String standings(String[] names, double[] scores, int count, boolean fishing)
    {
        double total = 0;
        if (!fishing)
        {
            for (int i = 0; i < count; ++i)
            {
                total += scores[i];
            }
        }
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < count; ++i)
        {
            if (i > 0)
            {
                result.append('\n');
            }
            double value = fishing ? scores[i] : (total > 0 ? (100.0 * scores[i]) / total : 0);
            result.append(String.format(Locale.ROOT, "%d. %s, %.6f%s", i + 1, names[i], value, fishing ? "m" : "%"));
        }
        return result.toString();
    }
}

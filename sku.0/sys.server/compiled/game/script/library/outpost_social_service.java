package script.library;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import script.obj_id;
import script.library.outpost_release.Entry;

/** The host controls the time, registered performance, and current regional service access. */
public final class outpost_social_service extends outpost_social
{
    private outpost_social_service() {}

    // M126. The engine clock and live song start are in whole game seconds.
    static Book arrangement(Entry e, obj_id stage) throws InterruptedException
    {
        Book b = new Book(e, stage, "leader", "track", "instrument", "measureSeconds", "role");
        Entry activity = outpost_extension.binding(e);
        check(hasScript(stage, "outpost.systems.ensemble")
            && activity.id.equals(getStringObjVar(stage, "outpost.systems.activityId"))
            && activity.fingerprint.equals(getStringObjVar(stage, "outpost.systems.activityPin")),
            "The enrolled stage and ensemble must share an approved activity");
        return b;
    }

    private static int music(Book b, obj_id player) throws InterruptedException
    {
        Entry stage = outpost_extension.binding(b.rule);
        obj_id lead = b.subject("leader");
        int track = b.amount("track"), instrument = b.amount("instrument");
        check(exact(stage, "activity", identity(b.host)) && !lead.equals(player) && playerHere(lead)
            && playerHere(player) && lead.isAuthoritative() && player.isAuthoritative()
            && nearby(player, b.host, stage.integer("range")) && nearby(lead, b.host, stage.integer("range"))
            && !ai_lib.isInCombat(player) && !ai_lib.isInCombat(lead) && getPerformanceType(player) == 0
            && getPerformanceType(lead) == track && getPerformanceStartTime(lead) > 0
            && getPerformanceStartTime(lead) <= getGameTime() && hasScript(lead, performance.MUSIC_HEARTBEAT_SCRIPT)
            && performance.getInstrumentFromPerformanceType(track) == getInstrumentAudioId(lead)
            && getInstrumentAudioId(player) == instrument
            && outpost_systems_community.participating(stage.id, b.host, lead),
            "No active lead or eligible accompanying instrument");
        obj_id group = getGroupObject(lead);
        check(grouped(group, lead) && grouped(group, player), "Join the same band");
        obj_id[] band = performance.getBandMembers(player);
        boolean first = false;
        if (band != null)
            for (obj_id performer : band)
                if (!player.equals(performer) && hasScript(performer, performance.MUSIC_HEARTBEAT_SCRIPT)
                    && getPerformanceType(performer) != 0)
                {
                    first = lead.equals(performer);
                    break;
                }
        int matching = performance.findMatchingPerformanceIndex(track, instrument);
        check(first && matching > 0 && performance.canUseInstrument(player, matching)
            && performance.canPerformSong(player, matching), "The band, song or skill changed");
        return matching;
    }

    /** Explicit request after equipping the new instrument. Return the next eligible engine second. */
    public static long cueMeasure(String id, obj_id stage, obj_id player) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M126");
        Book b = arrangement(e, stage);
        int matching = music(b, player);
        int start = getPerformanceStartTime(b.subject("leader"));
        int period = b.amount("measureSeconds");
        long due = start + (((long)getGameTime() - start) / period + 1) * period;
        check(due <= Integer.MAX_VALUE, "Performance clock rollover");
        String key = identity(player);
        b.put("start/" + key, start);
        b.put("due/" + key, due);
        b.put("track/" + key, matching);
        b.put("act/" + key, b.next());
        b.commit();
        check(utils.setScriptVar(stage, b.key + ".act" + key, b.next()), "Could not schedule this musician");
        return due;
    }

    /** A late cue is skipped. No mid-measure catch-up or backdated join. */
    public static boolean joinMeasure(String id, obj_id stage, obj_id player, long due) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M126");
        Book b = arrangement(e, stage);
        if (!isIdValid(player)) return false;
        String key = identity(player), witness = b.key + ".act" + key;
        if (due != getGameTime() || b.numOr("due/" + key, -1) != due || !utils.hasScriptVar(stage, witness)
            || b.num("act/" + key) != utils.getLongScriptVar(stage, witness)) return false;
        int matching = music(b, player);
        int start = getPerformanceStartTime(b.subject("leader"));
        if (b.num("track/" + key) != matching || b.num("start/" + key) != start
            || (due - start) % b.amount("measureSeconds") != 0) return false;
        b.rows.remove("due/" + key);
        b.rows.remove("start/" + key);
        b.rows.remove("track/" + key);
        b.rows.remove("act/" + key);
        b.commit();
        utils.removeScriptVar(stage, witness);
        boolean joined = false;
        try
        {
            performance.startMusic(player, "");
            if (getPerformanceType(player) == matching && getPerformanceStartTime(player) == start)
                joined = outpost_systems_community.social(outpost_extension.binding(e).id, stage, player, b.setting("role"), true);
            return joined;
        }
        finally
        {
            // This actor was silent on entry. A rejected role cannot leave a new song running.
            if (!joined && getPerformanceType(player) > 0 && hasScript(player, performance.MUSIC_HEARTBEAT_SCRIPT))
                performance.stopMusicNow(player);
        }
    }

    // M366. Categories are the actual GCW score keys. Fifty also represents an unknown category.
    private static final class Network
    {
        final Map<String, List<String>> routes = new HashMap<>();
        final String source;
        Network(Book b)
        {
            source = b.setting("source");
            for (String edge : b.setting("links").split(",", -1))
            {
                String[] nodes = parts(edge, ">", 2);
                routes.computeIfAbsent(nodes[0], key -> new ArrayList<>()).add(nodes[1]);
                routes.computeIfAbsent(nodes[1], key -> new ArrayList<>());
            }
            check(routes.containsKey(source), "Supply source absent from network");
        }
        Map<String, Integer> snapshot()
        {
            Map<String, Integer> scores = new TreeMap<>();
            for (String name : routes.keySet()) scores.put(name, getGcwImperialScorePercentile(name));
            return scores;
        }
        boolean connected(Map<String, Integer> scores, String target)
        {
            java.util.Set<String> visited = new java.util.HashSet<>();
            ArrayDeque<String> queue = new ArrayDeque<>();
            queue.add(source);
            while (!queue.isEmpty())
            {
                String node = queue.remove();
                if (!visited.add(node)) continue;
                int imperial = scores.get(node);
                if (imperial < 0 || imperial >= 50) continue;
                if (target.equals(node)) return true;
                queue.addAll(routes.get(node));
            }
            return false;
        }
    }

    /** Publish one immutable front decision. A score change during collection invalidates this update. */
    public static long updateSupply(String id, obj_id provider) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M366");
        Book b = new Book(e, provider, "source", "links", "seconds");
        Entry faction = outpost_extension.binding(e);
        Network network = new Network(b);
        Map<String, Integer> scores = network.snapshot();
        boolean open = open(faction, clock()) && faction.value("territory").equals(gcw.getGcwRegion(provider))
            && network.connected(scores, faction.value("territory")) && scores.equals(network.snapshot());
        // Repeated visits to an unchanged front share the same published revision.
        if (b.witnessed("revision") && b.version == b.num("revision") && b.alive("until")
            && b.matches("front", faction.value("territory")) && b.matches("state", open ? "connected" : "blocked"))
        {
            boolean same = true;
            for (Map.Entry<String, Integer> row : scores.entrySet())
                if (!b.matches("score/" + row.getKey(), Integer.toString(row.getValue())))
                {
                    same = false;
                    break;
                }
            if (same) return b.version;
        }
        b.rows.clear();
        b.put("front", faction.value("territory"));
        b.put("revision", b.next());
        b.put("until", b.until("seconds"));
        b.put("state", open ? "connected" : "blocked");
        for (Map.Entry<String, Integer> row : scores.entrySet()) b.put("score/" + row.getKey(), row.getValue());
        long revision = b.commit();
        b.witness("revision");
        return revision;
    }

    /** The caller must ask on each service use. No cached player buff can outlive a lost supply route. */
    public static boolean supplied(String id, obj_id provider, obj_id player, long revision, String service)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M366");
        Book b = new Book(e, provider, "source", "links", "seconds");
        if (!b.witnessed("revision") || b.version != revision || !b.alive("until")
            || !b.matches("state", "connected") || !playerHere(player) || !factions.isActiveRebel(player)) return false;
        Entry faction = outpost_extension.binding(e);
        if (!outpost_systems_combat.faction(faction.id, provider, player, service)) return false;
        Network network = new Network(b);
        for (Map.Entry<String, Integer> row : network.snapshot().entrySet())
            if (!b.matches("score/" + row.getKey(), Integer.toString(row.getValue())))
            {
                b.put("state", "blocked");
                b.commit();
                return false;
            }
        return true;
    }
}

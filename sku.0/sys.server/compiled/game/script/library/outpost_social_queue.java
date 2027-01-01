package script.library;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Dedicated reservation owners. These extensions do not create a second queue on a civic terminal. */
public final class outpost_social_queue extends outpost_social
{
    private outpost_social_queue() {}

    static Book line(Entry e, obj_id host, boolean arena) throws InterruptedException
    {
        Entry pool = outpost_extension.binding(e);
        Book b = arena ? new Book(e, host, "limit", "bands") : new Book(e, host, "limit");
        check(!hasScript(host, "outpost.systems.civic_terminal") && b.amount("limit") <= 256
            && exact(pool, "resources", identity(host)) && guildExists(pool.integer("owner"))
            && isIdValid(guildGetLeader(pool.integer("owner"))) && guildGetLeader(pool.integer("owner")).equals(getOwner(host))
            && exact(pool, "order", "fifo") && exact(pool, "eligibility", "guild-member")
            && !pool.value("release").startsWith("launch@") && pool.integer("capacity") == 1,
            "Use a dedicated single-place reservation owner");
        return b;
    }

    static boolean eligible(Book b, obj_id actor)
    {
        Entry pool = outpost_extension.binding(b.rule);
        return open(pool, clock()) && b.here(actor) && member(pool.integer("owner"), actor);
    }

    static boolean onFloor(Book b, obj_id actor)
    {
        String volume = outpost_extension.binding(b.rule).value("release");
        return eligible(b, actor) && hasTriggerVolume(b.host, volume) && isInTriggerVolume(b.host, volume, actor);
    }

    private static long deadline(Book b)
    {
        Entry pool = outpost_extension.binding(b.rule);
        return Math.min(window(pool)[1] / 1000L, b.now + pool.number("offer") / 1000L);
    }

    /** Each serial is durable, strictly increasing and independent of the player's current queue index. */
    static TreeMap<Long,obj_id> waiting(Book b)
    {
        TreeMap<Long,obj_id> result = new TreeMap<>();
        for (String key : b.rows.keySet())
            if (key.startsWith("wait/")) result.put(natural(key.substring(5)), b.who(key));
        return result;
    }

    static long enqueue(Book b, obj_id actor)
    {
        check(eligible(b, actor) && waiting(b).size() < b.amount("limit"), "No eligible queue place");
        b.put("wait/" + b.next(), actor);
        return b.next();
    }

    // M178. Native production receipts come only from the enrolled physical installation.
    public static long queueBatch(String id, obj_id factory, obj_id operator, obj_id schematic)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M178");
        return outpost_social_factory.submit(outpost_social_factory.station(e, factory), operator, schematic);
    }

    public static boolean runBatch(String id, obj_id factory, obj_id actor, long serial) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M178");
        return outpost_social_factory.start(outpost_social_factory.station(e, factory), actor, serial);
    }

    /** Reconcile a recorded final native transfer. These arguments cannot create a receipt. */
    public static boolean finishBatch(String id, obj_id factory, long serial, obj_id consumed, obj_id delivered)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M178");
        return outpost_social_factory.finish(outpost_social_factory.station(e, factory), serial, consumed, delivered);
    }

    public static boolean cancelBatch(String id, obj_id factory, obj_id actor, long serial)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M178");
        return outpost_social_factory.cancel(outpost_social_factory.station(e, factory), actor, serial);
    }

    // M237. A stage has one current act and at most one independent invitation for the next act.
    static boolean performing(obj_id actor)
    {
        return getPerformanceType(actor) > 0 && (hasScript(actor, performance.MUSIC_HEARTBEAT_SCRIPT)
            || hasScript(actor, performance.DANCE_HEARTBEAT_SCRIPT));
    }

    private static boolean refreshStage(Book b)
    {
        boolean changed = false;
        boolean occupied = b.has("current");
        if (occupied)
        {
            obj_id artist = b.who("current");
            if (!playerHere(artist) || !performing(artist) || b.num("start") != getPerformanceStartTime(artist)
                || !isInTriggerVolume(b.host, outpost_extension.binding(b.rule).value("release"), artist))
            {
                b.rows.remove("current");
                b.rows.remove("start");
                b.rows.remove("act");
                changed = true;
            }
        }
        if (!b.has("current") && b.has("standby"))
        {
            b.rows.remove("standby");
            b.put("until", deadline(b));
            changed = true;
        }
        for (long ticket : waiting(b).keySet())
        {
            obj_id candidate = b.who("wait/" + ticket);
            if (eligible(b, candidate) && (ticket != b.numOr("invite", -1) || b.has("standby") || b.alive("until"))) continue;
            b.rows.remove("wait/" + ticket);
            if (ticket == b.numOr("invite", -1))
            {
                b.rows.remove("invite");
                b.rows.remove("until");
                b.rows.remove("standby");
            }
            changed = true;
        }
        if (!b.has("invite") && !waiting(b).isEmpty())
        {
            b.put("invite", waiting(b).firstKey());
            b.put("until", deadline(b));
            changed = true;
        }
        return changed;
    }

    private static void stageCommit(Book b, long previous) throws InterruptedException
    {
        b.commit();
        if (b.has("invite") && !b.has("standby") && (previous != b.num("invite")
            || !utils.hasScriptVar(b.host, b.key + ".notified")
            || !b.get("until").equals(utils.getStringScriptVar(b.host, b.key + ".notified"))))
        {
            long ticket = b.num("invite");
            utils.setScriptVar(b.host, b.key + ".notified", b.get("until"));
            sendSystemMessage(b.who("wait/" + ticket), "You are next on stage. Respond at the sign-up board before "
                + getCalendarTimeStringGMT((int)b.num("until")) + " GMT.", null);
        }
    }

    public static long signUp(String id, obj_id stage, obj_id player) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M237");
        Book b = line(e, stage, false);
        check(eligible(b, player) && hasTriggerVolume(stage, outpost_extension.binding(e).value("release")),
            "Use the active stage board");
        long old = b.numOr("invite", -1);
        boolean changed = refreshStage(b);
        check(!b.is("current", player), "Finish this set before joining the line");
        for (long ticket : waiting(b).keySet())
            if (b.is("wait/" + ticket, player))
            {
                if (changed) stageCommit(b, old);
                return ticket;
            }
        long ticket = enqueue(b, player);
        refreshStage(b);
        stageCommit(b, old);
        return ticket;
    }

    public static long nextInvitation(String id, obj_id stage) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M237");
        Book b = line(e, stage, false);
        long old = b.numOr("invite", -1);
        if (refreshStage(b)) stageCommit(b, old);
        return b.numOr("invite", 0);
    }

    public static boolean confirmStandby(String id, obj_id stage, obj_id player, long ticket)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M237");
        Book b = line(e, stage, false);
        long old = b.numOr("invite", -1);
        boolean changed = refreshStage(b);
        boolean held = b.has("current") && b.is("wait/" + ticket, player) && b.numOr("invite", 0) == ticket;
        if (held)
        {
            b.put("standby", ticket);
            b.rows.remove("until");
            utils.removeScriptVar(stage, b.key + ".notified");
        }
        if (held || changed) stageCommit(b, old);
        return held;
    }

    public static boolean acceptStage(String id, obj_id stage, obj_id player, long ticket)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M237");
        Book b = line(e, stage, false);
        long old = b.numOr("invite", -1);
        boolean changed = refreshStage(b);
        if (b.has("current") || !b.is("wait/" + ticket, player) || b.numOr("invite", 0) != ticket
            || !onFloor(b, player) || !performing(player))
        {
            if (changed) stageCommit(b, old);
            return false;
        }
        b.put("current", player);
        b.put("act", ticket);
        b.put("start", getPerformanceStartTime(player));
        b.rows.remove("wait/" + ticket);
        b.rows.remove("invite");
        b.rows.remove("until");
        refreshStage(b);
        stageCommit(b, old);
        return true;
    }

    public static void leaveStage(String id, obj_id stage, obj_id player, long ticket) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M237");
        Book b = line(e, stage, false);
        long old = b.numOr("invite", -1);
        if (b.is("current", player) && b.num("act") == ticket)
        {
            b.rows.remove("current");
            b.rows.remove("act");
            b.rows.remove("start");
        }
        else if (b.is("wait/" + ticket, player))
        {
            b.rows.remove("wait/" + ticket);
            if (old == ticket)
            {
                b.rows.remove("invite");
                b.rows.remove("until");
                b.rows.remove("standby");
            }
        }
        else return;
        refreshStage(b);
        stageCommit(b, old);
    }


    // M397. The arena has one pairing owner. No script in this class starts combat or changes PvP ratings.
    static int rating(obj_id player) throws InterruptedException
    {
        if (!playerHere(player) || !hasObjVar(player, pvp.VAR_PVP_RATING) || ai_lib.isInCombat(player)) return -1;
        return pvp.getCurrentPvPRating(player);
    }

    private static boolean entrant(Book b, long ticket) throws InterruptedException
    {
        obj_id player = b.who("wait/" + ticket);
        return eligible(b, player) && rating(player) == b.num("rating/" + ticket);
    }

    private static void dropDuel(Book b, long ticket)
    {
        b.rows.remove("wait/" + ticket);
        b.rows.remove("rating/" + ticket);
        b.rows.remove("band/" + ticket);
    }

    private static void dissolve(Book b)
    {
        dropDuel(b, b.num("left"));
        dropDuel(b, b.num("right"));
        for (String field : new String[]{ "left", "right", "pair", "until", "yesLeft", "yesRight", "handed" })
            b.rows.remove(field);
    }

    private static boolean currentPair(Book b) throws InterruptedException
    {
        if (!b.has("pair")) return false;
        if (b.has("handed"))
        {
            Pair match = new Pair(b);
            if (live(match.left) && live(match.right) && pvpIsDueling(match.left, match.right)) return true;
        }
        if (!b.alive("until")) return false;
        long left = b.num("left"), right = b.num("right");
        return entrant(b, left) && entrant(b, right);
    }

    public static long queueDuel(String id, obj_id arena, obj_id player, int acceptedBand)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M397");
        Book b = line(e, arena, true);
        int score = rating(player);
        check(eligible(b, player) && score >= 0 && acceptedBand >= 0
            && contains(b.setting("bands").split(","), Integer.toString(acceptedBand)), "Choose an approved PvP rating range");
        if (b.has("pair") && !currentPair(b)) dissolve(b);
        for (long prior : waiting(b).keySet())
            if (b.is("wait/" + prior, player))
            {
                check(b.numOr("left", -1) != prior && b.numOr("right", -1) != prior, "Decline the current match first");
                dropDuel(b, prior);
            }
        long ticket = enqueue(b, player);
        b.put("rating/" + ticket, score);
        b.put("band/" + ticket, acceptedBand);
        return b.commit();
    }

    public static final class Pair
    {
        public final obj_id left, right;
        public final long number, until;
        public final boolean accepted;
        private Pair(Book b)
        {
            left = b.who("wait/" + b.get("left"));
            right = b.who("wait/" + b.get("right"));
            number = b.num("pair");
            until = b.num("until");
            accepted = b.has("yesLeft") && b.has("yesRight");
        }
    }

    /** Return the oldest compatible pair in a single write, or null if no two ranges intersect. */
    public static Pair matchDuel(String id, obj_id arena) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M397");
        Book b = line(e, arena, true);
        boolean changed = false;
        if (b.has("pair"))
        {
            if (currentPair(b)) return new Pair(b);
            dissolve(b);
            changed = true;
        }
        List<Long> eligible = new ArrayList<>();
        for (long ticket : waiting(b).keySet())
            if (entrant(b, ticket)) eligible.add(ticket);
            else
            {
                dropDuel(b, ticket);
                changed = true;
            }
        for (int i = 0; i < eligible.size(); ++i)
            for (int j = i + 1; j < eligible.size(); ++j)
            {
                long left = eligible.get(i), right = eligible.get(j);
                long gap = Math.abs(b.num("rating/" + left) - b.num("rating/" + right));
                if (gap > b.num("band/" + left) || gap > b.num("band/" + right)) continue;
                if (pvpIsDueling(b.who("wait/" + left), b.who("wait/" + right))) continue;
                b.put("left", left);
                b.put("right", right);
                b.put("pair", b.next());
                b.put("until", deadline(b));
                b.commit();
                return new Pair(b);
            }
        if (changed) b.commit();
        return null;
    }

    public static boolean answerDuel(String id, obj_id arena, obj_id player, long number, boolean accept)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M397");
        Book b = line(e, arena, true);
        if (!b.has("pair") || b.num("pair") != number || b.has("handed")) return false;
        Pair pair = new Pair(b);
        check(pair.left.equals(player) || pair.right.equals(player), "This offer belongs to another entrant");
        if (!accept || !currentPair(b))
        {
            dissolve(b);
            b.commit();
            return false;
        }
        b.put(pair.left.equals(player) ? "yesLeft" : "yesRight", number);
        b.commit();
        return true;
    }

    /** Consume only at the real duel invitation boundary. The normal duel checks still apply. */
    public static Pair dispatchDuel(String id, obj_id arena, long pair) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M397");
        Book b = line(e, arena, true);
        if (!b.has("pair") || b.num("pair") != pair || b.has("handed")) return null;
        Pair match = new Pair(b);
        if (!currentPair(b) || pvpIsDueling(match.left, match.right))
        {
            dissolve(b);
            b.commit();
            return null;
        }
        if (!match.accepted || !onFloor(b, match.left) || !onFloor(b, match.right)) return null;
        b.put("handed", pair);
        b.commit();
        return match;
    }

    public static void leaveDuel(String id, obj_id arena, obj_id player, long ticket) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M397");
        Book b = line(e, arena, true);
        if (!b.is("wait/" + ticket, player)) return;
        if (ticket == b.numOr("left", 0) || ticket == b.numOr("right", 0))
        {
            if (b.has("handed"))
            {
                Pair match = new Pair(b);
                if (live(match.left) && live(match.right) && pvpIsDueling(match.left, match.right)) return;
            }
            dissolve(b);
        }
        else dropDuel(b, ticket);
        b.commit();
    }
}

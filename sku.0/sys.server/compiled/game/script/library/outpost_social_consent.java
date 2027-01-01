package script.library;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import script.custom_var;
import script.obj_id;
import script.ranged_int_custom_var;
import script.vector;
import script.library.outpost_release.Entry;

/** Revocable views. A viewer never receives an unapproved draft or a mutable backing object. */
public final class outpost_social_consent extends outpost_social
{
    private outpost_social_consent() {}

    // M008. The approved exhibit is the permanent owner of the freeze, never a copy of the player.
    public static final class Bronze
    {
        public final int species, gender, posture;
        public final float scale, yaw;
        public final long revision;
        public final Map<String, Integer> features;

        private Bronze(Book b)
        {
            species = Integer.parseInt(b.get("species"));
            gender = Integer.parseInt(b.get("gender"));
            posture = Integer.parseInt(b.get("posture"));
            scale = Float.parseFloat(b.get("scale"));
            yaw = Float.parseFloat(b.get("yaw"));
            revision = b.version;
            Map<String, Integer> face = new TreeMap<>();
            for (Map.Entry<String, String> row : b.rows.entrySet())
                if (row.getKey().startsWith("face/"))
                    face.put(row.getKey().substring(5), Integer.valueOf(row.getValue()));
            check(!face.isEmpty(), "No captured customization");
            features = Collections.unmodifiableMap(face);
        }
    }

    static boolean guildHall(Book b) throws InterruptedException
    {
        return guildHall(b.host, b.subject("hall"), b.amount("guild"));
    }

    static boolean guildHall(obj_id host, obj_id hall, int guild) throws InterruptedException
    {
        if (!live(hall) || !player_structure.isGuildHall(hall) || getLocation(host) == null
            || !enrolled(guild, getOwner(hall))) return false;
        obj_id[] rooms = getCellIds(hall);
        return rooms != null && java.util.Arrays.asList(rooms).contains(getLocation(host).cell);
    }

    public static long castBronze(String id, obj_id exhibit, obj_id founder, long expected) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M008");
        Book b = new Book(e, exhibit, "guild", "founder", "hall");
        b.expect(expected);
        check(b.rows.isEmpty() && founder != null && founder.equals(b.subject("founder"))
            && member(b.amount("guild"), founder) && guildHall(b) && b.here(founder), "Founder approval required at the exhibit");
        check(!outpost_social_exhibit.enabled(b) || outpost_social_exhibit.pose(getPosture(founder)),
            "Stand, crouch or sit for the casting");
        custom_var[] vars = getAllCustomVars(founder);
        check(vars != null && vars.length > 0, "No character customization");
        float scale = getScale(founder);
        float yaw = getYaw(founder);
        check(Float.isFinite(scale) && scale > 0 && Float.isFinite(yaw), "Invalid pose");
        b.put("subject", founder);
        b.put("species", getSpecies(founder));
        b.put("gender", getGender(founder));
        b.put("posture", getPosture(founder));
        b.put("scale", Float.toString(scale));
        b.put("yaw", Float.toString(yaw));
        for (custom_var v : vars)
        {
            check(v instanceof ranged_int_custom_var && v.getVarName() != null && !v.getVarName().isEmpty(),
                "Unsupported face control");
            String key = "face/" + v.getVarName();
            check(!b.has(key), "Duplicate face control");
            b.put(key, ((ranged_int_custom_var)v).getValue());
        }
        return b.commit();
    }

    public static Bronze exhibitView(String id, obj_id exhibit, obj_id visitor) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M008");
        Book b = new Book(e, exhibit, "guild", "founder", "hall");
        return b.here(visitor) && guildHall(b) && b.is("subject", b.subject("founder"))
            && enrolled(b.amount("guild"), b.subject("founder")) ? new Bronze(b) : null;
    }

    public static long withdrawBronze(String id, obj_id exhibit, obj_id founder, long revision)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M008");
        Book b = new Book(e, exhibit, "guild", "founder", "hall");
        b.expect(revision);
        check(playerHere(founder) && b.is("subject", founder), "Only the subject can withdraw this likeness");
        b.rows.clear();
        try { return b.commit(); }
        finally { outpost_social_exhibit.removeDisplay(exhibit); }
    }

    // M082. Pin the pair before the first approval. One record commits both inscriptions together.
    static obj_id ringHolder(obj_id item) throws InterruptedException
    {
        if (!live(item) || !item.isLoaded() || !item.isAuthoritative() || item.isBeingDestroyed()
            || !isObjectPersisted(item) || getGameObjectType(item) != GOT_jewelry_ring || isInSecureTrade(item))
            return null;
        obj_id holder = utils.getContainingPlayer(item);
        if (!playerHere(holder)) return null;
        obj_id parent = getContainedBy(item);
        // A bank, offered container or a pet pack cannot stand in for a ring at this registry.
        return isIdValid(parent) && (holder.equals(parent) || parent.equals(utils.getInventoryContainer(holder)))
            ? holder : null;
    }

    static boolean together(Book b, obj_id first, obj_id second) throws InterruptedException
    {
        return b.here(first) && b.here(second) && !first.equals(second) && canSee(first, second)
            && canSee(second, first) && !b.subject("left").equals(b.subject("right"))
            && first.equals(ringHolder(b.subject("left"))) && second.equals(ringHolder(b.subject("right")));
    }

    static boolean proposalOpen(Book b) throws InterruptedException
    {
        return !b.has("sealed") && b.alive("until") && b.witnessed("proposal")
            && together(b, b.who("first"), b.who("second"));
    }

    public static long proposeRings(String id, obj_id registry, obj_id first, obj_id second, String inscription)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M082");
        Book b = new Book(e, registry, "left", "right", "seconds");
        check(!b.has("sealed") && !proposalOpen(b) && together(b, first, second),
            "Both current ring holders must be at the registry with no open offer");
        b.rows.clear();
        b.put("proposal", b.next());
        b.put("first", first);
        b.put("second", second);
        b.put("inscription", plain(inscription));
        b.put("until", b.until("seconds"));
        long number = b.commit();
        b.witness("proposal");
        return number;
    }

    public static long answerRings(String id, obj_id registry, obj_id actor, long proposal, String reviewed,
        boolean accept) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M082");
        Book b = new Book(e, registry, "left", "right", "seconds");
        b.expect(proposal);
        check(!b.has("sealed") && playerHere(actor) && (b.is("second", actor) || b.is("first", actor)),
            "No open proposal for this owner");
        if (!accept)
            b.rows.clear();
        else
        {
            check(b.is("second", actor) && b.matches("inscription", reviewed) && proposalOpen(b),
                "The proposal, owners or rings changed");
            b.rows.clear();
            b.put("sealed", b.next());
            b.put("inscription", reviewed);
        }
        return b.commit();
    }

    public static String inscription(String id, obj_id registry, obj_id item, obj_id owner) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M082");
        Book b = new Book(e, registry, "left", "right", "seconds");
        if (!b.has("sealed") || !b.here(owner) || !isIdValid(item) ||
            !(item.equals(b.subject("left")) || item.equals(b.subject("right"))) || !owner.equals(ringHolder(item)))
            return null;
        return b.get("inscription");
    }

    // M244. An offer is a copy of the chosen fields. No live look-up can enlarge it.
    public static final class Introduction
    {
        public final String pronouns, biography;
        public final long revision;
        private Introduction(Book b)
        {
            pronouns = b.rows.get("pronouns");
            biography = b.rows.get("bio");
            revision = b.version;
        }
    }

    static boolean canIntroduce(Book b, obj_id recipient)
    {
        return playerHere(b.host) && !b.host.equals(recipient) && b.here(recipient) && canSee(b.host, recipient)
            && !isIgnoring(recipient, getPlayerName(b.host)) && !isIgnoring(b.host, getPlayerName(recipient));
    }

    public static long introduce(String id, obj_id author, obj_id recipient, String pronouns, String bio)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M244");
        Book b = new Book(e, author, "seconds");
        check(canIntroduce(b, recipient) && (pronouns != null || bio != null), "Choose a nearby recipient and a field");
        b.rows.clear();
        if (pronouns != null) b.put("pronouns", plain(pronouns));
        if (bio != null) b.put("bio", plain(bio));
        b.put("recipient", recipient);
        b.put("until", b.until("seconds"));
        return b.commit();
    }

    public static long answerCard(String id, obj_id author, obj_id recipient, long shown, boolean accept)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M244");
        Book b = new Book(e, author, "seconds");
        b.expect(shown);
        check(b.is("recipient", recipient) && playerHere(recipient) && !b.has("accepted"), "No current invitation");
        if (!accept) b.rows.clear();
        else
        {
            check(b.alive("until") && canIntroduce(b, recipient),
                "The introduction expired");
            b.put("accepted", shown);
        }
        return b.commit();
    }

    public static Introduction readCard(String id, obj_id author, obj_id recipient) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M244");
        Book b = new Book(e, author, "seconds");
        return b.has("accepted") && b.alive("until") && b.is("recipient", recipient)
            && canIntroduce(b, recipient) ? new Introduction(b) : null;
    }

    public static long withdrawCard(String id, obj_id author, long shown, boolean biography, boolean pronouns)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M244");
        Book b = new Book(e, author, "seconds");
        b.expect(shown);
        check(playerHere(author) && (biography || pronouns), "Select at least one field to withdraw");
        if (biography) b.rows.remove("bio");
        if (pronouns) b.rows.remove("pronouns");
        if (!b.has("bio") && !b.has("pronouns")) b.rows.clear();
        return b.commit();
    }


    // M049. Aliases are venue presentation. Chat, block and report still address the actual player.
    static boolean playing(obj_id artist)
    {
        return playerHere(artist) && getPerformanceType(artist) > 0
            && (hasScript(artist, performance.MUSIC_HEARTBEAT_SCRIPT)
                || hasScript(artist, performance.DANCE_HEARTBEAT_SCRIPT));
    }

    static boolean performing(Book b) throws InterruptedException
    {
        if (!b.witnessed("act") || !b.alive("until"))
            return false;
        obj_id actor = b.who("artist");
        return b.inVolume(actor) && playing(actor) && getPerformanceStartTime(actor) == b.num("start")
            && getPerformanceType(actor) == b.num("type");
    }

    private static void beginAct(Book b, obj_id artist)
    {
        check(b.inVolume(artist) && playing(artist), "Begin a performance inside the venue");
        b.put("artist", artist);
        b.put("start", getPerformanceStartTime(artist));
        b.put("type", getPerformanceType(artist));
        b.put("act", b.next());
        b.put("until", b.until("seconds"));
    }

    private static void forgetAct(Book b)
    {
        for (String field : new String[]{ "artist", "start", "type", "act", "until", "alias" })
            b.rows.remove(field);
    }

    public static long stageName(String id, obj_id stage, obj_id actor, String name) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M049");
        Book b = new Book(e, stage, "volume", "seconds");
        check(!performing(b) || b.is("artist", actor), "Another artist has this stage");
        beginAct(b, actor);
        b.put("alias", plain(name));
        b.put("account/" + b.next(), actor);
        long version = b.commit();
        b.witness("act");
        return version;
    }

    public static final class Billing
    {
        public final String alias;
        public final obj_id performer;
        public final long act;
        private Billing(Book b)
        {
            alias = b.get("alias");
            performer = b.who("artist");
            act = b.num("act");
        }
    }

    static String muteKey(obj_id viewer, obj_id actor)
    {
        return "mute/" + identity(viewer) + "/" + identity(actor);
    }

    public static Billing billing(String id, obj_id stage, obj_id viewer) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M049");
        Book b = new Book(e, stage, "volume", "seconds");
        if (!performing(b))
        {
            if (b.has("act"))
            {
                forgetAct(b);
                b.commit();
            }
            return null;
        }
        return b.inVolume(viewer) && canSee(viewer, b.who("artist"))
            && !b.has(muteKey(viewer, b.who("artist"))) ? new Billing(b) : null;
    }

    public static void muteBill(String id, obj_id stage, obj_id viewer, long act, boolean mute)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M049");
        Book b = new Book(e, stage, "volume", "seconds");
        check(playerHere(viewer) && act > 0, "No listener");
        String key = muteKey(viewer, b.who("account/" + act));
        if (mute) b.put(key, act);
        else b.rows.remove(key);
        b.commit();
    }

    /** Called by a server-side report handler. Do not expose this historical lookup as a player query. */
    public static obj_id reportSubject(String id, obj_id stage, obj_id moderator, long act) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M049");
        Book b = new Book(e, stage, "volume", "seconds");
        check(playerHere(moderator) && isGod(moderator), "A server moderator is required");
        return b.who("account/" + act);
    }

    public static void retireName(String id, obj_id stage, obj_id artist, long act) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M049");
        Book b = new Book(e, stage, "volume", "seconds");
        if (b.is("artist", artist) && b.num("act") == act)
        {
            forgetAct(b);
            b.commit();
        }
    }

    // M279. The dancer grants a particular operator and a particular performance a single lease.
    private static String label(Book b)
    {
        return "outpost_" + b.rule.value("scope") + "_" + b.get("act");
    }

    private static boolean unlight(Book b) throws InterruptedException
    {
        if (!b.has("act") || b.has("cleared")) return true;
        long act = b.num("act");
        // Retire the grant before touching presentation. Keep undelivered cleanup durable.
        if (!b.has("revoked"))
        {
            b.put("revoked", act);
            b.commit();
            b = new Book(b.rule, b.host, "volume", "director", "seconds");
            if (b.numOr("revoked", -1) != act) return false;
        }
        // An unused grant never touched the dancer. No live target is needed to retire it.
        if (b.has("uncued")) return true;
        obj_id target = b.who("artist");
        if (!live(target)) return false;
        if (hasObjectEffect(target, label(b))) removeObjectEffect(target, label(b));
        if (hasObjectEffect(target, label(b))) return false;
        // A departing dancer must not have to return after a confirmed removal.
        b.put("cleared", act);
        b.commit();
        return true;
    }

    public static long permitLight(String id, obj_id stage, obj_id dancer) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M279");
        Book b = new Book(e, stage, "volume", "director", "seconds");
        check(!b.has("act") || b.has("revoked"), "Release the earlier stage grant first");
        if (b.has("act"))
        {
            long earlier = b.num("act");
            check(unlight(b), "Wait for earlier spotlight cleanup");
            b = new Book(e, stage, "volume", "director", "seconds");
            check(b.numOr("revoked", -1) == earlier, "The previous stage grant changed");
        }
        check(b.inVolume(b.subject("director")) && !b.subject("director").equals(dancer)
            && b.inVolume(dancer) && hasScript(dancer, performance.DANCE_HEARTBEAT_SCRIPT),
            "A dancer and director must be on stage");
        b.rows.clear();
        beginAct(b, dancer);
        b.put("uncued", b.num("act"));
        long act = b.commit();
        b.witness("act");
        return act;
    }

    public static boolean cueLight(String id, obj_id stage, obj_id director, long act) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M279");
        Book b = new Book(e, stage, "volume", "director", "seconds");
        check(b.subject("director").equals(director) && b.has("act") && b.num("act") == act && !b.has("revoked"),
            "Stale stage cue");
        obj_id dancer = b.who("artist");
        if (!performing(b) || !b.inVolume(director) || !hasScript(dancer, performance.DANCE_HEARTBEAT_SCRIPT))
        {
            unlight(b);
            return false;
        }
        if (b.has("uncued"))
        {
            // Persist the cleanup obligation before the native effect can be visible.
            b.rows.remove("uncued");
            b.commit();
        }
        if (!hasObjectEffect(dancer, label(b)))
            addObjectEffect(dancer, "appearance/pt_entertainer_spotlight.prt", "", vector.zero, 1.0f, label(b));
        return hasObjectEffect(dancer, label(b));
    }

    /** Call on exit, performance stop, logout, withdrawal, unload, and for a stale timer's exact grant. */
    public static boolean releaseLight(String id, obj_id stage, obj_id actor, long act) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M279");
        Book b = new Book(e, stage, "volume", "director", "seconds");
        if (!b.has("act") || b.num("act") != act) return true;
        check(b.is("artist", actor) || b.subject("director").equals(actor)
            || b.has("revoked") || !performing(b), "Unrelated spotlight request");
        return unlight(b);
    }

    public static boolean sweepLight(String id, obj_id stage) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M279");
        Book b = new Book(e, stage, "volume", "director", "seconds");
        if (!b.has("act")) return true;
        if (b.has("revoked") || !performing(b) || !b.inVolume(b.subject("director")))
            return unlight(b);
        return true;
    }
}

package script.library;

import java.util.Arrays;
import script.obj_id;
import script.library.outpost_release.Entry;

/** Guild actions on their enrolled registrar, calendar, or conflict owner. Never writes native guild powers. */
public final class outpost_social_guild extends outpost_social
{
    private outpost_social_guild() {}

    static boolean leader(int guildId, obj_id actor)
    {
        return member(guildId, actor) && actor.equals(guildGetLeader(guildId));
    }

    // M231
    public enum Office { MEMBER, ROSTER, FACILITY, BOTH }

    static obj_id facility(Book b, String chapter)
    {
        for (String entry : b.setting("chapters").split(",", -1))
        {
            String[] pair = parts(entry, "@", 2);
            if (pair[0].equals(chapter)) return object(pair[1]);
        }
        throw new IllegalArgumentException("Unknown guild chapter");
    }

    static boolean officer(Book b, obj_id actor, String chapter, Office action)
    {
        int guildId = b.amount("guild");
        if (!member(guildId, actor)) return false;
        String key = identity(actor);
        return b.matches("chapter/" + key, chapter) && b.is("leader/" + key, guildGetLeader(guildId))
            && (b.matches("office/" + key, Office.BOTH.name()) || b.matches("office/" + key, action.name()));
    }

    private static void removeMember(Book b, String key)
    {
        b.rows.remove("chapter/" + key);
        b.rows.remove("leader/" + key);
        b.rows.remove("office/" + key);
    }

    /** Reconcile only a complete native membership read. Keep the signed owner on every write. */
    static boolean reconcile(Book b)
    {
        int guildId = b.amount("guild");
        obj_id[] members = guildGetMemberIds(guildId);
        obj_id current = guildGetLeader(guildId);
        if (members == null || !isIdValid(current) || !Arrays.asList(members).contains(current)) return false;
        java.util.Set<obj_id> present = new java.util.HashSet<>(Arrays.asList(members));
        boolean changed = false;
        for (String field : b.rows.keySet().toArray(new String[0]))
        {
            if (!field.startsWith("chapter/")) continue;
            String key = field.substring(8);
            if (!present.contains(object(key)))
            {
                removeMember(b, key);
                changed = true;
            }
            else if (b.has("leader/" + key) && !b.is("leader/" + key, current))
            {
                b.rows.remove("leader/" + key);
                b.put("office/" + key, Office.MEMBER.name());
                changed = true;
            }
        }
        if (changed) b.commit();
        return changed;
    }

    public static long rosterVersion(String id, obj_id registrar, obj_id actor) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M231");
        Book b = new Book(e, registrar, "guild", "chapters");
        check(member(b.amount("guild"), actor) && b.here(actor), "Guild member required");
        return b.version;
    }

    /** A transfer is always to MEMBER. A separate confirmed decision is required for fresh office. */
    public static long assignChapter(String id, obj_id registrar, obj_id actor, obj_id recruit,
        String chapter, long expected) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M231");
        Book b = new Book(e, registrar, "guild", "chapters");
        b.expect(expected);
        int guildId = b.amount("guild");
        facility(b, chapter);
        check(member(guildId, recruit) && b.here(actor) && b.here(recruit), "Visit the registrar together");
        String key = identity(recruit);
        check(leader(guildId, actor) || (!b.has("chapter/" + key) && officer(b, actor, chapter, Office.ROSTER)),
            "Only a guild leader may transfer a chapter member");
        removeMember(b, key);
        b.put("chapter/" + key, chapter);
        b.put("office/" + key, Office.MEMBER.name());
        return b.commit();
    }

    public static long appointOfficer(String id, obj_id registrar, obj_id actor, obj_id officer,
        String chapter, Office office, long expected) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M231");
        Book b = new Book(e, registrar, "guild", "chapters");
        b.expect(expected);
        int guildId = b.amount("guild");
        check(leader(guildId, actor) && b.here(actor) && member(guildId, officer)
            && b.matches("chapter/" + identity(officer), chapter) && office != null, "Current leader and chapter required");
        b.put("office/" + identity(officer), office.name());
        b.put("leader/" + identity(officer), actor);
        return b.commit();
    }

    public static boolean enterFacility(String id, obj_id registrar, obj_id actor, String chapter, obj_id room)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M231");
        Book b = new Book(e, registrar, "guild", "chapters");
        return facility(b, chapter).equals(room) && nearby(actor, room, INTERACTION)
            && officer(b, actor, chapter, Office.FACILITY);
    }

    /** A trusted membership-removal event invalidates office even if the same player later rejoins. */
    public static void leaveGuild(String id, obj_id registrar, obj_id former) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M231");
        Book b = new Book(e, registrar, "guild", "chapters");
        int guildId = b.amount("guild");
        obj_id[] roster = guildGetMemberIds(guildId);
        obj_id leader = guildGetLeader(guildId);
        check(isIdValid(former) && roster != null && isIdValid(leader) && Arrays.asList(roster).contains(leader)
            && !Arrays.asList(roster).contains(former), "Membership removal has not settled");
        if (!b.has("chapter/" + identity(former))) return;
        removeMember(b, identity(former));
        b.commit();
    }

    // M236. The notice is a projection of the actual approved event. Civic admissions are separate.
    static Book calendar(Entry e, obj_id board) throws InterruptedException
    {
        return new Book(e, board, "guild", "organizer", "title");
    }

    static boolean current(Book b, Entry event)
    {
        if (!identity(b.host).equals(event.value("objects")) || !hasScript(b.host, "outpost.systems.event_kiosk")
            || !event.id.equals(getStringObjVar(b.host, "outpost.systems.eventId"))
            || !event.fingerprint.equals(getStringObjVar(b.host, "outpost.systems.eventPin"))
            || !cityExists(event.integer("sponsor"))
            || getLocatedInCityId(b.host) != event.integer("sponsor") || !atRegion(b.host, event.list("venue"))
            || !enrolled(b.amount("guild"), b.subject("organizer")) || clock() >= window(event)[1]) return false;
        String[] status = read(b.host, "outpost.systems.event", event);
        return status.length == 0 || "open".equals(status[0]);
    }

    public static long announce(String id, obj_id board, obj_id organizer) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M236");
        Book b = calendar(e, board);
        Entry event = outpost_extension.binding(e);
        check(b.rows.isEmpty() && b.here(organizer) && b.subject("organizer").equals(organizer)
            && member(b.amount("guild"), organizer) && current(b, event), "No approved booking for this organizer");
        b.put("event", event.fingerprint);
        b.put("posted", b.next());
        return b.commit();
    }

    static void hide(Book b) throws InterruptedException
    {
        String key = b.key + ".pages";
        if (!utils.hasScriptVar(b.host, key)) return;
        int[] pages = utils.getIntArrayScriptVar(b.host, key);
        utils.removeScriptVar(b.host, key);
        if (pages != null)
            for (int page : pages)
                if (page >= 0) forceCloseSUIPage(page);
    }

    private static boolean displayed(Book b, Entry event) throws InterruptedException
    {
        if (b.has("posted") && b.matches("event", event.fingerprint) && current(b, event)) return true;
        hide(b);
        return false;
    }

    /** Called from the actual kiosk. Track only pages created during this object's lifetime. */
    public static int showSchedule(String id, obj_id board, obj_id visitor) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M236");
        Book b = calendar(e, board);
        Entry event = outpost_extension.binding(e);
        if (!displayed(b, event) || !b.here(visitor) || city.isCityBanned(visitor, event.integer("sponsor"))) return -1;
        long[] times = window(event);
        String text = plain(b.setting("title")) + "\n" + getCalendarTimeStringGMT((int)(times[0] / 1000))
            + " - " + getCalendarTimeStringGMT((int)(times[1] / 1000)) + " GMT";
        int page = sui.msgbox(board, visitor, text, "outpostScheduleDismissed");
        if (page < 0) return -1;
        String key = b.key + ".pages";
        int[] pages = utils.hasScriptVar(board, key) ? utils.getIntArrayScriptVar(board, key) : new int[0];
        if (pages == null)
        {
            forceCloseSUIPage(page);
            return -1;
        }
        pages = Arrays.copyOf(pages, pages.length + 1);
        pages[pages.length - 1] = page;
        if (!utils.setScriptVar(board, key, pages))
        {
            forceCloseSUIPage(page);
            return -1;
        }
        return page;
    }

    public static void dismissSchedule(String id, obj_id board, int page) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M236");
        Book b = calendar(e, board);
        String key = b.key + ".pages";
        if (!utils.hasScriptVar(board, key)) return;
        int[] pages = utils.getIntArrayScriptVar(board, key);
        if (pages == null) return;
        int[] other = Arrays.stream(pages).filter(pid -> pid != page).toArray();
        if (other.length == 0) utils.removeScriptVar(board, key);
        else utils.setScriptVar(board, key, other);
    }

    public static boolean refreshSchedule(String id, obj_id board) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M236");
        Book b = calendar(e, board);
        return displayed(b, outpost_extension.binding(e));
    }

    public static boolean cancelShow(String id, obj_id board, obj_id actor) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M236");
        Book b = calendar(e, board);
        int guildId = b.amount("guild");
        check(b.here(actor) && (leader(guildId, actor) || (b.subject("organizer").equals(actor)
            && member(guildId, actor))), "Only the current organizer or guild leader may withdraw this show");
        if (b.has("posted"))
        {
            b.rows.remove("posted");
            b.put("withdrawn", b.next());
            b.commit();
        }
        hide(b);
        return b.has("withdrawn");
    }

    // M393. A conflict has exactly one registrar for both sides. Expiry never creates a new side.
    static Book conflict(Entry e, obj_id registrar) throws InterruptedException
    {
        return new Book(e, registrar, "left", "right", "allies", "periods");
    }

    static int interval(Book b, int side, int ally) throws InterruptedException
    {
        int left = b.amount("left"), right = b.amount("right");
        int sponsor = outpost_extension.binding(b.rule).integer("organization");
        check(sponsor == left || sponsor == right, "Unrelated war sponsor");
        check(left != right && (side == left || side == right) && ally != left && ally != right
            && contains(b.setting("allies").split(","), Integer.toString(ally)), "Unknown conflict party");
        check(guildExists(left) && guildExists(right) && guildExists(ally) && isIdValid(guildGetLeader(ally))
            && guild.hasDeclaredWarAgainst(left, right) && guild.hasDeclaredWarAgainst(right, left)
            && !guild.hasDeclaredWarAgainst(ally, side) && !guild.hasDeclaredWarAgainst(side, ally),
            "The war or allied relationship cannot be confirmed");
        for (String period : b.setting("periods").split(","))
        {
            String[] limits = parts(period, "/", 2);
            int start = positive(limits[0]), end = positive(limits[1]);
            if (b.now >= start && b.now < end) return end;
        }
        throw new IllegalArgumentException("A current approved reinforcement treaty is required");
    }

    public static long offerAlliance(String id, obj_id registrar, obj_id commander, int ally)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M393");
        Book b = conflict(e, registrar);
        check(playerHere(commander) && leader(getGuildId(commander), commander), "Side leader required");
        int side = getGuildId(commander);
        int end = interval(b, side, ally);
        check(!b.alive("lease/" + ally) || !b.is("leader/" + ally, guildGetLeader(ally))
            || !b.is("sponsor/" + ally, commander), "Existing approved reinforcement term");
        check(b.numOr("pledge/" + ally, side) == side && (!b.alive("expires/" + ally)
            || b.num("side/" + ally) == side), "Another side holds this invitation or pledge");
        if (b.alive("expires/" + ally) && b.has("offer/" + ally) && b.is("command/" + ally, commander))
            return b.num("offer/" + ally);
        b.put("side/" + ally, side);
        b.put("command/" + ally, commander);
        b.put("expires/" + ally, end);
        b.put("offer/" + ally, b.next());
        return b.commit();
    }

    public static long acceptAlliance(String id, obj_id registrar, obj_id commander, long invitation)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M393");
        Book b = conflict(e, registrar);
        check(playerHere(commander) && leader(getGuildId(commander), commander), "Ally leader required");
        int ally = getGuildId(commander);
        int side = positive(b.get("side/" + ally));
        check(b.num("offer/" + ally) == invitation && b.alive("expires/" + ally)
            && b.is("command/" + ally, guildGetLeader(side)) && b.numOr("pledge/" + ally, side) == side,
            "Stale invitation or opposite-side pledge");
        b.put("lease/" + ally, interval(b, side, ally));
        b.put("pledge/" + ally, side);
        b.put("leader/" + ally, commander);
        b.put("sponsor/" + ally, guildGetLeader(side));
        b.put("term/" + ally, b.next());
        b.rows.remove("offer/" + ally);
        return b.commit();
    }

    static boolean deployed(Book b, obj_id player, int side, long term) throws InterruptedException
    {
        if (!playerHere(player)) return false;
        int ally = getGuildId(player);
        if (!member(ally, player) || b.numOr("pledge/" + ally, 0) != side || b.numOr("term/" + ally, 0) != term
            || !b.alive("lease/" + ally) || !b.is("leader/" + ally, guildGetLeader(ally))
            || !b.is("sponsor/" + ally, guildGetLeader(side))) return false;
        int permissions = guildGetMemberPermissions(ally, player);
        return (permissions & guild.GUILD_PERMISSION_WAR_INCLUSION) != 0
            && (permissions & guild.GUILD_PERMISSION_WAR_EXCLUSION) == 0 && b.num("lease/" + ally) == interval(b, side, ally);
    }

    public static boolean enlistAlly(String id, obj_id registrar, obj_id player, int side, long term)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M393");
        Book b = conflict(e, registrar);
        if (!deployed(b, player, side, term)) return false;
        String key = "roster/" + identity(player);
        if (b.has(key) && b.num(key) != side) return false;
        b.put(key, side);
        b.put("signed/" + identity(player), term);
        b.commit();
        return true;
    }

    public static boolean allyAllowed(String id, obj_id registrar, obj_id player, int side)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M393");
        Book b = conflict(e, registrar);
        return playerHere(player) && b.numOr("roster/" + identity(player), 0) == side
            && deployed(b, player, side, b.numOr("signed/" + identity(player), 0));
    }
}

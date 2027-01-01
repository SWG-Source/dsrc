package script.library;

import script.dictionary;
import script.obj_id;
import script.library.outpost_release.Entry;

/**
 * Single-authority venue actions. Offers and seats live on the station, end
 * on unload and confer no inventory, ownership, payment or persistent award.
 */
public final class outpost_items_sessions extends outpost_items_support
{
    private outpost_items_sessions() {}

    private static final String SESSION = ROOT + "session";
    private static final String REVISION = ROOT + "sessionRevision";
    private static final String CABINET = ROOT + "cabinet";
    private static final String GAME = "playing";
    private static final String OWNER = "ownerDecision";
    private static final String GUEST = "guestDecision";
    private static final String HELD = "held";

    private static dictionary saved(obj_id target, String field) throws InterruptedException
    {
        return here(target) && utils.hasScriptVar(target, field) ? utils.getDictionaryScriptVar(target, field) : null;
    }

    static long revision(obj_id station) throws InterruptedException
    {
        return utils.hasScriptVar(station, REVISION) ? utils.getLongScriptVar(station, REVISION) : 0L;
    }

    private static void change(obj_id station, dictionary record) throws InterruptedException
    {
        long next = Math.addExact(revision(station), 1L);
        requireState(utils.setScriptVar(station, REVISION, next), "The venue could not advance the offer.");
        if (record == null)
            utils.removeScriptVar(station, SESSION);
        else
            requireState(utils.setScriptVar(station, SESSION, record), "The venue could not save the offer.");
        sendDirtyObjectMenuNotification(station);
    }

    private static boolean current(dictionary record)
    {
        long now = System.currentTimeMillis();
        return record != null && now >= record.getLong("opened") && now < record.getLong("deadline") &&
            outpost_release.sequence() == record.getLong("sequence") &&
            outpost_release.release().equals(record.getString("release"));
    }

    private static dictionary game(obj_id station)
    {
        dictionary data = new dictionary();
        data.put("game", "mahjong");
        data.put("table", station);
        return data;
    }

    /** Release only this station's matching seat, including delayed callbacks. */
    public static void release(obj_id station) throws InterruptedException
    {
        // OnDestroy may already have flagged the station. Retire its own
        // reservation even though it no longer qualifies for live actions.
        if (!isIdValid(station) || !station.isAuthoritative() || !utils.hasScriptVar(station, SESSION))
            return;
        dictionary record = utils.getDictionaryScriptVar(station, SESSION);
        if (record == null)
            return;
        if (here(station))
            change(station, null);
        else
            utils.removeScriptVar(station, SESSION);
        if (GAME.equals(record.getString("phase")))
        {
            obj_id guest = record.getObjId("guest");
            dictionary seat = saved(guest, CABINET);
            if (seat != null && same(station, seat.getObjId("station")) &&
                same(guest, seat.getObjId("guest")) && record.getLong("serial") == seat.getLong("serial") &&
                record.getLong("opened") == seat.getLong("opened") &&
                record.getLong("deadline") == seat.getLong("deadline"))
            {
                utils.removeScriptVar(guest, CABINET);
                if (isPlayerConnected(guest))
                    clientMinigameClose(guest, game(station));
            }
        }
        // Invalidating the server record makes any old dialog inert. Never
        // close a recycled page ID belonging to a different interaction.
    }

    private static void schedule(obj_id station, dictionary record) throws InterruptedException
    {
        long left = record.getLong("deadline") - System.currentTimeMillis();
        dictionary alarm = new dictionary();
        alarm.put("opened", record.getLong("opened"));
        alarm.put("serial", record.getLong("serial"));
        alarm.put("deadline", record.getLong("deadline"));
        if (left <= 0 || !messageTo(station, "outpostExpiry", alarm, left / 1000.0f, false))
        {
            release(station);
            throw new IllegalArgumentException("The venue could not reserve time for this session.");
        }
    }

    public static void expire(obj_id station, dictionary alarm) throws InterruptedException
    {
        dictionary record = saved(station, SESSION);
        if (record == null || alarm == null || record.getLong("serial") != alarm.getLong("serial") ||
            record.getLong("opened") != alarm.getLong("opened") ||
            record.getLong("deadline") != alarm.getLong("deadline"))
            return;
        if (!current(record))
            release(station);
        else
            schedule(station, record); // Floating-point callback times can round down.
    }

    private static dictionary begin(Entry rule, obj_id station, obj_id building, obj_id guest, long duration)
        throws InterruptedException
    {
        requireState(duration > 0 && duration <= Integer.MAX_VALUE, "The session needs a valid duration.");
        long now = System.currentTimeMillis();
        dictionary row = new dictionary();
        row.put("station", station);
        row.put("owner", getOwner(building));
        row.put("guest", guest);
        row.put("building", building);
        row.put("cell", getLocation(station).cell);
        row.put("opened", now);
        row.put("serial", Math.addExact(revision(station), 1L));
        row.put("deadline", Math.addExact(now, duration));
        row.put("sequence", outpost_release.sequence());
        row.put("release", outpost_release.release());
        row.put("rule", rule.id);
        row.put("fingerprint", rule.fingerprint);
        if (!"galaxy.activity/1".equals(rule.capability))
        {
            row.put("policy", rule.value("policy"));
            row.put("terms", rule.value("revision"));
        }
        return row;
    }

    /** Stop using stale offers even when a queued expiry message is delayed. */
    private static dictionary live(Entry rule, obj_id station) throws InterruptedException
    {
        installed(station, rule);
        dictionary record = saved(station, SESSION);
        if (record == null)
            return null;
        obj_id building = record.getObjId("building");
        if (!current(record) || !rule.fingerprint.equals(record.getString("fingerprint")) ||
            !rule.id.equals(record.getString("rule")) || !same(station, record.getObjId("station")) ||
            (!"galaxy.activity/1".equals(rule.capability) &&
                (!rule.value("policy").equals(record.getString("policy")) ||
                 !rule.value("revision").equals(record.getString("terms")))) ||
            !here(building) || !same(getOwner(building), record.getObjId("owner")) ||
            !here(record.getObjId("guest")) || !isPlayerConnected(record.getObjId("guest")) ||
            !same(getContainedBy(station), record.getObjId("cell")))
        {
            release(station);
            return null;
        }
        // A visitor who has left the room cannot hold a seat. A disappeared
        // owner, a lost entry right or a changed switch ends an open offer.
        try
        {
            if (GAME.equals(record.getString("phase")))
            {
                obj_id guest = record.getObjId("guest");
                dictionary seat = saved(guest, CABINET);
                requireState(seat != null && same(station, seat.getObjId("station")) &&
                    seat.getLong("serial") == record.getLong("serial") &&
                    seat.getLong("opened") == record.getLong("opened") &&
                    same(building, room(guest, station, false)), "The seat has been released.");
            }
            else
            {
                participants(station, record);
                if ("galaxy.custody/1".equals(rule.capability))
                {
                    guestFixture(rule, station);
                    requireState(outpost_items_house.switchRevision(station) == record.getLong("power"),
                        "The switch has changed.");
                }
                else
                    outpost_items_house.fixture(station);
            }
        }
        catch (IllegalArgumentException invalid)
        {
            release(station);
            return null;
        }
        return record;
    }

    private static String interval(long millis)
    {
        if (millis % 60000 == 0)
            return millis == 60000 ? "1 minute" : (millis / 60000) + " minutes";
        if (millis % 1000 == 0)
            return millis == 1000 ? "1 second" : (millis / 1000) + " seconds";
        return millis + " ms";
    }

    static String prompt(Entry rule, obj_id player, obj_id station) throws InterruptedException
    {
        dictionary row = live(rule, station);
        obj_id building = room(player, station, false);
        if ("galaxy.activity/1".equals(rule.capability))
        {
            if (row == null)
                return "Play Galactic Tiles for up to " + interval(rule.number("duration")) +
                    "? This is a private practice session with no prize or ranking. Use the cabinet again to leave.";
            requireState(same(player, row.getObjId("guest")), "The cabinet is in use.");
            return "Leave Galactic Tiles and release this cabinet?";
        }
        if (row == null)
        {
            requireState(!same(player, getOwner(building)), "A visitor must request this interaction.");
            String terms = " The owner will see your name. No charge. Terms " + rule.value("revision") + ".";
            if ("galaxy.custody/1".equals(rule.capability))
            {
                guestFixture(rule, station);
                return "Ask the owner for one use of this switch within " + interval(rule.number("term")) +
                    "? The owner may revoke unused access." + terms;
            }
            outpost_items_house.fixture(station);
            return "Ask the owner to offer you a private Dazzle preview within " + interval(rule.number("validity")) +
                "? You can still decline." + terms;
        }
        if (same(player, row.getObjId("owner")))
            return "Cancel this invitation or revoke the guest’s remaining use?";
        requireState(same(player, row.getObjId("guest")), "Another visitor is using this station.");
        return HELD.equals(row.getString("phase"))
            ? "Use your one activation to turn this fixture on?" : "Withdraw this request?";
    }

    public static void activity(String id, obj_id player, obj_id station, long expectedRevision)
        throws InterruptedException
    {
        Entry rule = outpost_release.require(id, "galaxy.activity/1");
        matchingTemplate(station, rule.value("station"));
        exact(rule, "activity", "mahjong");
        exact(rule, "fee", "free");
        exact(rule, "scoring", "local-only");
        exact(rule, "reward", "none");
        exact(rule, "exit", "leave-or-expire");
        requireState(rule.integer("participants") == 1 &&
            !hasScript(station, "systems.tcg.tcg_video_game") &&
            !hasScript(station, "systems.tcg.tcg_video_game_series4"),
            "Use a dedicated single-seat cabinet without a score handler.");
        dictionary seat = live(rule, station);
        requireState(expectedRevision == revision(station), "Cabinet availability changed. Reopen the menu.");
        obj_id building = room(player, station, false);
        if (seat != null)
        {
            requireState(GAME.equals(seat.getString("phase")) && same(player, seat.getObjId("guest")),
                "The cabinet is in use.");
            release(station);
            return;
        }
        peaceful(player);
        requireState(!current(saved(player, CABINET)), "Leave the previous cabinet first.");
        seat = begin(rule, station, building, player, rule.number("duration"));
        seat.put("phase", GAME);
        change(station, seat);
        if (!utils.setScriptVar(player, CABINET, seat))
        {
            release(station);
            throw new IllegalArgumentException("This character could not reserve the cabinet.");
        }
        schedule(station, seat);
        if (!clientMinigameOpen(player, game(station)))
        {
            release(station);
            throw new IllegalArgumentException("The game could not open Galactic Tiles.");
        }
    }

    private static void participants(obj_id station, dictionary row) throws InterruptedException
    {
        obj_id owner = row.getObjId("owner"), guest = row.getObjId("guest");
        peaceful(owner);
        peaceful(guest);
        requireState(!same(owner, guest) && same(row.getObjId("building"), room(owner, station, true)) &&
            same(row.getObjId("building"), room(guest, station, false)) &&
            player_structure.canEnter(row.getObjId("building"), guest) &&
            canSee(owner, guest) && canSee(guest, owner), "Both participants must be authorized and present in this room.");
    }

    private static void offer(obj_id station, dictionary row, obj_id recipient, String phase, String prompt)
        throws InterruptedException
    {
        requireState(current(row), "This invitation has expired.");
        int page = sui.msgbox(station, recipient, prompt + " No charge. Terms " + row.getString("terms") + ".",
            sui.YES_NO, "Outpost", "outpostDecision");
        requireState(page >= 0, "The invitation could not be presented.");
        row.put("phase", phase);
        row.put("page", page);
        row.put("recipient", recipient);
        change(station, row);
    }

    private static void request(Entry rule, obj_id player, obj_id station, boolean borrowing)
        throws InterruptedException
    {
        obj_id building = room(player, station, false);
        long duration = rule.number(borrowing ? "term" : "validity");
        dictionary row = begin(rule, station, building, player, duration);
        participants(station, row);
        if (borrowing)
            row.put("power", outpost_items_house.switchRevision(station));
        String request = borrowing ? " requests one activation of this switch. You can revoke the unused right here."
            : " asks you to offer a private Dazzle preview. They must confirm before the effect plays.";
        offer(station, row, row.getObjId("owner"), OWNER,
            getPlayerName(player) + request + " The request expires " + interval(duration) + " after it began.");
        schedule(station, row);
    }

    private static void guestFixture(Entry rule, obj_id station)
    {
        outpost_items_house.fixture(station);
        requireState(rule.number("subject") == station.getValue() && !hasCondition(station, CONDITION_ON),
            "Only the registered, switched-off fixture can be lent.");
    }

    public static void custody(String id, obj_id player, obj_id station, long expectedRevision)
        throws InterruptedException
    {
        Entry rule = outpost_release.require(id, "galaxy.custody/1");
        exact(rule, "rights", "activate");
        exact(rule, "transfer", "none");
        exact(rule, "recall", "owner");
        exact(rule, "recovery", "revoke-on-unload");
        dictionary row = live(rule, station);
        requireState(expectedRevision == revision(station), "The guest right changed. Reopen the menu.");
        if (row == null)
        {
            guestFixture(rule, station);
            request(rule, player, station, true);
            return;
        }
        room(player, station, false);
        boolean owner = same(player, row.getObjId("owner"));
        requireState(owner || same(player, row.getObjId("guest")), "This right belongs to another guest.");
        if (owner || !HELD.equals(row.getString("phase")))
        {
            release(station);
            return;
        }
        participants(station, row);
        guestFixture(rule, station);
        if (outpost_items_house.switchRevision(station) != row.getLong("power"))
        {
            release(station);
            throw new Refusal("The switch changed. Request a new approval.");
        }
        // Consume on the station before the one bounded action. It is a
        // revocable opportunity, with no sale, escrow, title or object transfer.
        release(station);
        outpost_items_house.changePower(rule, station, row.getLong("power"), 0L, true);
    }

    public static void consent(String id, obj_id player, obj_id station, long expectedRevision)
        throws InterruptedException
    {
        Entry rule = outpost_release.require(id, "galaxy.consent/1");
        exact(rule, "purpose", "private-dazzle");
        exact(rule, "audience", "participant-only");
        exact(rule, "context", "same-room");
        exact(rule, "withdrawal", "until-playback");
        outpost_items_house.fixture(station);
        dictionary row = live(rule, station);
        requireState(expectedRevision == revision(station), "The invitation changed. Reopen the menu.");
        if (row == null)
            request(rule, player, station, false);
        else
        {
            room(player, station, false);
            requireState(same(player, row.getObjId("owner")) || same(player, row.getObjId("guest")),
                "This invitation belongs to another guest.");
            release(station);
        }
    }

    /** The SUI owner is the station. Match its live page and intended recipient before honoring any response. */
    public static void decide(obj_id station, dictionary params) throws InterruptedException
    {
        dictionary row = saved(station, SESSION);
        if (row == null || params == null || !params.containsKey("pageId") ||
            !(OWNER.equals(row.getString("phase")) || GUEST.equals(row.getString("phase"))) ||
            params.getInt("pageId") != row.getInt("page") || !same(sui.getPlayerId(params), row.getObjId("recipient")))
            return;
        if (sui.getIntButtonPressed(params) != sui.BP_OK)
        {
            release(station);
            return;
        }
        try
        {
            String id = row.getString("rule");
            boolean borrowing = outpost_release.has(id, "galaxy.custody/1");
            Entry rule = borrowing ? outpost_release.require(id, "galaxy.custody/1") :
                outpost_release.require(id, "galaxy.consent/1");
            row = live(rule, station);
            if (row == null)
                return;
            obj_id expected = row.getObjId(OWNER.equals(row.getString("phase")) ? "owner" : "guest");
            requireState(same(expected, sui.getPlayerId(params)), "This offer belongs to another participant.");
            participants(station, row);
            obj_id guest = row.getObjId("guest");
            if (borrowing)
            {
                requireState(OWNER.equals(row.getString("phase")), "The guest right has already been issued.");
                guestFixture(rule, station);
                requireState(outpost_items_house.switchRevision(station) == row.getLong("power"),
                    "The switch changed while the request was open.");
                row.put("phase", HELD);
                change(station, row);
                sendSystemMessage(guest, "The owner approved one activation. Use the switch before the request expires.", null);
            }
            else if (OWNER.equals(row.getString("phase")))
            {
                offer(station, row, guest, GUEST, getPlayerName(row.getObjId("owner")) +
                    " offers a single private Dazzle effect on your character. Play it now? Only you will see it.");
            }
            else
            {
                release(station);
                // The obj_id overload is visible to nearby observers. This
                // explicit recipient array restricts delivery to the guest.
                requireState(playClientEffectObj(new obj_id[] { guest }, performance.EFFECT_DAZZLE_1, guest, ""),
                    "The private effect could not be sent.");
            }
        }
        catch (IllegalArgumentException changed)
        {
            release(station);
            throw changed;
        }
    }
}
